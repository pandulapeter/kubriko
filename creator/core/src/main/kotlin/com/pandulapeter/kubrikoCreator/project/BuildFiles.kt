/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.project

import java.io.File
import java.io.IOException

/**
 * Tells which files of the project at [rootDirectory] decide how it is built, so that changing one is running code with
 * the user's rights the next time Gradle starts: its build scripts and their settings, its version catalogs, `gradle` and
 * `buildSrc`, IntelliJ's run configurations, whose properties builds are given, and every included build, which is where projects keep plugins of their own. An included build is a folder a settings file
 * includes, or one holding a settings file itself. Reads the project's settings files when it is made; blocks.
 */
public class BuildFiles(rootDirectory: File) {
    private val root = rootDirectory.canonicalFile
    private val includedBuilds = findIncludedBuilds()

    /**
     * Whether the file at [path], from the project's root with `/` between its folders, is one. Blocks.
     */
    public operator fun contains(path: String): Boolean {
        val names = path.lowercase().split('/')
        return names.first() in buildFolders || runConfigurationFiles.any(path.lowercase()::startsWith) || isBuildFileName(names.last()) || includedBuilds.any { path.startsWith("$it/", ignoreCase = true) } || isInNestedBuild(path)
    }

    /**
     * Whether building the project, whose files are at [paths], runs code of its own modules too, because a build script
     * hands one to KSP, kapt, the Java compiler, Kotlin's, or Android's lint to run ([moduleRunByBuild]). Blocks.
     */
    public fun runModules(paths: Collection<String>): Boolean = paths.any { path ->
        isBuildCode(path) && try {
            moduleRunByBuild.containsMatchIn(File(root, path).readText())
        } catch (_: IOException) {
            File(root, path).exists()
        }
    }

    /**
     * Whether the file at [path] is a build script, or code of the project's own Gradle plugins, which may add dependencies too.
     */
    public fun isBuildCode(path: String): Boolean {
        val name = path.lowercase()
        return scriptSuffixes.any(name::endsWith) || (pluginCodeSuffixes.any(name::endsWith) && (name.startsWith("buildsrc/") || includedBuilds.any { path.startsWith("$it/", ignoreCase = true) }))
    }

    private fun isBuildFileName(name: String) = name.startsWith("gradlew") || buildSuffixes.any(name::endsWith) || name == "gradle.properties" || name == "local.properties"

    private fun isInNestedBuild(path: String) = generateSequence(path.substringBeforeLast('/', "")) { it.substringBeforeLast('/', "") }
        .takeWhile { it.isNotEmpty() }
        .any { folder -> settingsFileNames.any { File(root, "$folder/$it").isFile } }

    /**
     * The folders the settings files include, and those the included ones include in turn, by their paths from the root. One
     * that is the project itself or outside it is left out.
     */
    private fun findIncludedBuilds(): Set<String> {
        val found = LinkedHashSet<String>()
        val unread = ArrayDeque(listOf(root))
        while (unread.isNotEmpty()) {
            val folder = unread.removeFirst()
            settingsFileNames.flatMap { includesIn(File(folder, it)) }.forEach { target ->
                val included = resolve(folder, target)
                if (included != null && found.add(included.relativeTo(root).invariantSeparatorsPath)) unread += included
            }
        }
        return found
    }

    private fun resolve(folder: File, target: String) = try {
        val path = target.replace(leadingVariable, "")
        val base = if (path == target) folder else root
        File(path).let { if (it.isAbsolute) it else File(base, path) }.canonicalFile.takeIf { it != root && it.startsWith(root) }
    } catch (_: IOException) {
        null
    }

    private fun includesIn(settings: File) = try {
        if (settings.isFile) includeBuild.findAll(settings.readText()).map { it.groupValues[1] }.toList() else emptyList()
    } catch (_: IOException) {
        emptyList()
    }

    private companion object {
        val buildFolders = setOf("gradle", "buildsrc")
        val runConfigurationFiles = listOf(".run/", ".idea/runconfigurations/", ".idea/workspace.xml")
        val scriptSuffixes = listOf(".gradle", ".gradle.kts")
        val buildSuffixes = scriptSuffixes + ".versions.toml"
        val pluginCodeSuffixes = listOf(".kt", ".kts", ".java", ".groovy")
        val settingsFileNames = listOf("settings.gradle.kts", "settings.gradle")

        /**
         * The folder an `includeBuild` names, in either language's settings file, as text or as a `file`.
         */
        val includeBuild = Regex("""includeBuild\s*\(?\s*(?:file\s*\(\s*)?["']([^"'\r\n]+)["']""")

        /**
         * A module given to a configuration whose code the build runs, in either language, by its path or its accessor:
         * `ksp(project(":x"))`, `"kaptTest"(projects.x)`, `add("kspDesktop", project(":x"))`, `annotationProcessor project(':x')`.
         * One given through a variable isn't found.
         */
        val moduleRunByBuild = Regex("""\b(?:ksp|kapt|\w*[aA]nnotationProcessor|kotlin\w*CompilerPluginClasspath|lintChecks)\w*["']?[\s(,]+(?:\w+\.)*(?:project\s*\(|projects\s*\.)""")

        /**
         * A project's folder ahead of a path (`$rootDir/`, `${rootProject.projectDir}/`).
         */
        val leadingVariable = Regex("""^\$(?:\w+|\{[\w.]+\})/""")
    }
}
