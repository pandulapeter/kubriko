/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.foundation.HttpDownloads
import com.pandulapeter.kubrikoCreator.project.KubrikoArtifact
import java.io.File
import java.io.IOException
import java.net.http.HttpResponse
import java.time.Duration
import java.util.zip.ZipFile

/**
 * The sources of Kubriko's libraries, read from their sources jars: Maven Local's, Gradle's cache, or otherwise
 * downloaded from Maven Central into [cacheDirectory]. A download that failed is tried again only after
 * [RETRY_FAILED_DOWNLOAD_AFTER], so that a computer without a network answers at once. Every call blocks.
 *
 * @param nanoTime The clock failed downloads are remembered by.
 * @param download Saves what is at a URL into a file, or fails with an [IOException].
 */
internal class KubrikoSources(
    private val cacheDirectory: File,
    private val home: File = File(System.getProperty("user.home")),
    private val nanoTime: () -> Long = System::nanoTime,
    private val download: (url: String, target: File) -> Unit = ::httpDownload,
) {
    private val failedDownloads = mutableMapOf<String, Long>()

    /**
     * A declaration found in the sources: the file it is in, and the library that has it.
     */
    data class Found(
        val artifact: KubrikoArtifact,
        val path: String,
        val text: String,
    )

    /**
     * What a search came to: the declaration, if a library has it, and the libraries looked at before it whose sources
     * couldn't be read, which a search that found nothing can't speak for.
     */
    data class Search(
        val found: Found?,
        val unreadable: List<KubrikoArtifact>,
    )

    /**
     * Searches Kubriko [version] for the source file that declares the class, interface, or object [name] (its simple
     * name), the engine first.
     */
    @Synchronized
    fun find(name: String, version: String): Search {
        val declaration = Regex("""(?m)^\s*(?:(?:public|internal|sealed|abstract|open|data|value|enum|annotation|fun|expect|actual)\s+)*(?:class|interface|object|typealias)\s+""" + Regex.escape(name) + """\b""")
        val unreadable = mutableListOf<KubrikoArtifact>()
        KubrikoArtifact.entries.forEach { artifact ->
            val jar = sourcesJarOf(artifact, version)
            if (jar == null) {
                unreadable += artifact
                return@forEach
            }
            try {
                ZipFile(jar).use { zip ->
                    zip.entries().asSequence().filter { !it.isDirectory && it.name.endsWith(".kt") }.forEach { entry ->
                        val text = zip.getInputStream(entry).bufferedReader().readText()
                        if (declaration.containsMatchIn(text)) return Search(Found(artifact, entry.name, text), unreadable)
                    }
                }
            } catch (_: IOException) {
                unreadable += artifact
            }
        }
        return Search(null, unreadable)
    }

    private fun sourcesJarOf(artifact: KubrikoArtifact, version: String): File? {
        val fileName = "${artifact.artifactId}-$version-sources.jar"
        val groupPath = KubrikoArtifact.GROUP.replace('.', '/')
        File(home, ".m2/repository/$groupPath/${artifact.artifactId}/$version/$fileName").takeIf { it.isFile }?.let { return it }
        File(home, ".gradle/caches/modules-2/files-2.1/${KubrikoArtifact.GROUP}/${artifact.artifactId}/$version").listFiles()
            ?.firstNotNullOfOrNull { File(it, fileName).takeIf(File::isFile) }?.let { return it }
        val cached = File(cacheDirectory, fileName)
        if (cached.isFile) return cached
        failedDownloads[fileName]?.let { if (nanoTime() - it < RETRY_FAILED_DOWNLOAD_AFTER.toNanos()) return null }
        val partial = File(cacheDirectory, "$fileName.download")
        return try {
            cacheDirectory.mkdirs()
            download("$MAVEN_CENTRAL/$groupPath/${artifact.artifactId}/$version/$fileName", partial)
            partial.renameTo(cached)
            failedDownloads -= fileName
            cached.takeIf { it.isFile }
        } catch (_: IOException) {
            failedDownloads[fileName] = nanoTime()
            null
        } finally {
            // Gone already when it was renamed: what is left is half a download, or one that couldn't be renamed.
            partial.delete()
        }
    }

    internal companion object {
        val RETRY_FAILED_DOWNLOAD_AFTER: Duration = Duration.ofMinutes(5)
        private val DOWNLOAD_TIMEOUT: Duration = Duration.ofSeconds(30)
        private const val MAVEN_CENTRAL = "https://repo1.maven.org/maven2"

        private fun httpDownload(url: String, target: File) {
            HttpDownloads.get(url, HttpResponse.BodyHandlers.ofFile(target.toPath()), DOWNLOAD_TIMEOUT)
        }
    }
}
