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

import com.pandulapeter.kubrikoCreator.actors.CreatorProjectSettings
import com.pandulapeter.kubrikoCreator.foundation.writeTextAtomically
import java.io.File

/**
 * Keeps the Kubriko side of an opted-in project's build in step with its code and with Kubriko Creator: the project
 * depends on exactly the Kubriko libraries its sources use (generated code included, so a game without keys has no
 * keyboard plugin), at the version Kubriko Creator itself was built with, which embedded Scene editing needs.
 *
 * Only the Kubriko entries of `gradle/libs.versions.toml`, the lines adding them in the `build.gradle.kts` of the module that
 * holds the game's code, and Kubriko Creator's own repository blocks in `settings.gradle.kts` (Maven Local, and JitPack for
 * the audio plugin) change. A project without those files is left alone, as is one whose build file has no place for
 * what it lacks, which [KubrikoBuildFileChanges.missingArtifacts] names. A library a module the code depends on hands on
 * to it isn't added again. A project on a newer Kubriko version than Kubriko Creator's keeps it.
 *
 * @param sourceDirectory The Kotlin source folder of the game's code, relative to [rootDirectory], which tells its module.
 * @param useMavenLocal Whether [kubrikoVersion] is a development build in Maven Local, which the project's settings
 *   then have to look in.
 * @param isAvailable Whether a Kubriko version can be downloaded from where the project would look for it. A project is
 *   never moved to one that can't, since nothing would build: it keeps its own version, and [sync] says why.
 * @param ownWrites Where the changes are noted, as Creator's own whoever changed the sources, since they follow the sources
 *   as the generated code does.
 */
public class KubrikoBuildFiles(
    private val rootDirectory: File,
    private val kubrikoVersion: String,
    private val useMavenLocal: Boolean,
    private val sourceDirectory: String = CreatorProjectSettings.DEFAULT_SOURCE_DIRECTORY,
    private val isAvailable: (String) -> Boolean = { true },
    private val ownWrites: OwnWrites = OwnWrites(),
) {
    private val moduleDependencies = ModuleDependencies(rootDirectory)

    /**
     * Brings the build files up to date with the sources.
     *
     * @return What changed, or null if the project has no build file or version catalog of a kind Kubriko Creator can read.
     */
    public fun sync(): KubrikoBuildFileChanges? {
        val catalogText = read(CATALOG_FILE) ?: return null
        val module = ResourceScanner.moduleOf(rootDirectory, sourceDirectory)
        val buildFile = buildFileOf(module)
        val buildText = read(buildFile) ?: return null
        val projectVersion = VersionCatalog.kubrikoVersion(catalogText) ?: return null
        val unavailableVersion = kubrikoVersion.takeIf { compareVersions(projectVersion, it) <= 0 && projectVersion != it && !isAvailable(it) }
        val version = if (compareVersions(projectVersion, kubrikoVersion) > 0 || unavailableVersion != null) projectVersion else kubrikoVersion
        val sourceSet = sourceSetOf(sourceDirectory)
        val (used, usedInCommon) = usedArtifacts(module, sourceSet)
        val aliases = VersionCatalog.kubrikoLibraries(catalogText)
        val accessors = KubrikoArtifact.entries.associateWith { VersionCatalog.accessorOf(aliases[it] ?: VersionCatalog.aliasOf(it)) }
        val namedBy = KubrikoArtifact.entries.associateWith { artifact ->
            listOf(accessors.getValue(artifact)) + aliases[artifact]?.let { VersionCatalog.bundlesHolding(catalogText, listOf(it)) }.orEmpty().map { VersionCatalog.accessorOf("bundles-$it") }
        }
        val addedToCommon = usedInCommon.filter { artifact ->
            namedBy.getValue(artifact).let { names -> !BuildScript.isAddedTo(buildText, COMMON_SOURCE_SET, names) && !moduleDependencies.isHandedOn(module, COMMON_SOURCE_SET, names) }
        }
        val addedToOwn = (used - usedInCommon).filter { artifact ->
            namedBy.getValue(artifact).let { names -> names.none { BuildScript.refersTo(buildText, it) } && !moduleDependencies.isHandedOn(module, sourceSet, names) }
        }
        val added = addedToCommon + addedToOwn
        val removed = aliases.keys.filter { it !in used && BuildScript.refersTo(buildText, accessors.getValue(it)) }
        val changedBuild = BuildScript.withDependencies(buildText, addedToCommon.map(accessors::getValue), removed.map(accessors::getValue), COMMON_SOURCE_SET)
            ?.let { BuildScript.withDependencies(it, addedToOwn.map(accessors::getValue), emptyList(), sourceSet) }
            ?: return KubrikoBuildFileChanges(version = projectVersion, missingArtifacts = added.map { it.artifactId }.sorted())
        // In a module beside others, the entries this one never used are the others'.
        val unusedAliases = aliases.filter { (artifact, _) -> artifact !in used && (module.isEmpty() || artifact in removed) && !BuildScript.refersTo(changedBuild, accessors.getValue(artifact)) }
            .let { unused -> if (unused.isEmpty()) unused else unused.filterNot { (artifact, alias) -> isNamedElsewhere(catalogText, buildFile, alias, namedBy.getValue(artifact)) } }
        val completeCatalog = VersionCatalog.withKubrikoVersion(
            VersionCatalog.withKubrikoLibraries(catalogText, used.filter { it !in aliases && (it in added || BuildScript.refersTo(buildText, accessors.getValue(it))) }, emptyList()),
            version,
        )
        // In this order the build file never names an entry the catalog lacks, wherever the writes are interrupted.
        write(CATALOG_FILE, catalogText, completeCatalog)
        write(buildFile, buildText, changedBuild)
        write(CATALOG_FILE, completeCatalog, VersionCatalog.withKubrikoLibraries(completeCatalog, emptyList(), unusedAliases.values))
        read(SETTINGS_FILE)?.let { settings ->
            val withMavenLocal = if (version == kubrikoVersion) withRepository(settings, MAVEN_LOCAL_REPOSITORY, useMavenLocal, isFirst = true) else settings
            // The settings serve every module, whose code may play sounds where this one's no longer does.
            val audioPlayback = namedBy.getValue(KubrikoArtifact.AUDIO_PLAYBACK)
            val isAudioPlaybackNamed = {
                audioPlayback.any { BuildScript.refersTo(changedBuild, it) } ||
                    isNamedElsewhere(catalogText, buildFile, aliases[KubrikoArtifact.AUDIO_PLAYBACK] ?: VersionCatalog.aliasOf(KubrikoArtifact.AUDIO_PLAYBACK), audioPlayback)
            }
            val needsJitPack = KubrikoArtifact.AUDIO_PLAYBACK in used || (JITPACK_REPOSITORY in settings && isAudioPlaybackNamed())
            write(SETTINGS_FILE, settings, withRepository(withMavenLocal, JITPACK_REPOSITORY, needsJitPack, isFirst = false))
        }
        return KubrikoBuildFileChanges(
            addedArtifacts = added.map { it.artifactId }.sorted(),
            removedArtifacts = removed.filter { !BuildScript.refersTo(changedBuild, accessors.getValue(it)) }.map { it.artifactId }.sorted(),
            previousVersion = projectVersion.takeIf { it != version },
            version = version,
            isNewerThanCreator = version != kubrikoVersion && unavailableVersion == null,
            unavailableVersion = unavailableVersion,
        )
    }

    /**
     * Whether the catalog's library called [alias], which [accessors] name, is in one of its bundles, or named by a build script other
     * than [buildFile] or by the code of the project's own Gradle plugins.
     */
    private fun isNamedElsewhere(catalogText: String, buildFile: String, alias: String, accessors: List<String>): Boolean {
        if (accessors.size > 1) return true
        val buildFiles = BuildFiles(rootDirectory)
        return ProjectTree.walk(rootDirectory).filter { it.isFile }.any { file ->
            val path = file.relativeTo(rootDirectory).invariantSeparatorsPath
            path != buildFile && path != CATALOG_FILE && buildFiles.isBuildCode(path) && file.readText().let { text -> "\"$alias\"" in text || accessors.any { BuildScript.refersTo(text, it) } }
        }
    }

    /**
     * The Kubriko libraries each source file names, kept by its length and modification time, so that a sync reads only
     * the files that changed since the last one.
     */
    private val artifactsBySource = HashMap<File, SourceArtifacts>()

    /**
     * The libraries the code of [module] uses, and those of them that its common code does where the game's own is in another
     * [sourceSet], which has to be given them itself.
     */
    private fun usedArtifacts(module: String, sourceSet: String): Pair<Set<KubrikoArtifact>, Set<KubrikoArtifact>> {
        val sourcesFolder = File(File(rootDirectory, module), SOURCE_DIRECTORY)
        val sources = ProjectTree.walkWithinSources(sourcesFolder).filter { it.isFile && it.extension == "kt" }.toSet()
        artifactsBySource.keys.retainAll(sources)
        val commonFolder = File(sourcesFolder, COMMON_SOURCE_SET).takeIf { sourceSet != COMMON_SOURCE_SET }
        val used = KubrikoArtifact.ALWAYS_USED.toMutableSet()
        val usedInCommon = mutableSetOf<KubrikoArtifact>()
        sources.forEach { file ->
            val length = file.length()
            val lastModified = file.lastModified()
            val artifacts = artifactsBySource[file]?.takeIf { it.length == length && it.lastModified == lastModified }?.artifacts
                ?: KubrikoArtifact.namedIn(file.readText()).also { artifactsBySource[file] = SourceArtifacts(length, lastModified, it) }
            used += artifacts
            if (commonFolder != null && file.startsWith(commonFolder)) usedInCommon += artifacts
        }
        return used to usedInCommon
    }

    private class SourceArtifacts(val length: Long, val lastModified: Long, val artifacts: Set<KubrikoArtifact>)

    private fun read(path: String) = File(rootDirectory, path).takeIf { it.isFile }?.readText()?.withUnixLineBreaks()

    private fun write(path: String, before: String, after: String) {
        if (after == before) return
        val file = File(rootDirectory, path)
        ownWrites.editing(listOf(file), writers = emptySet()) { file.writeTextAtomically(after.withEachLineBreakOf(file.readText())) }
    }

    public companion object {
        internal const val CATALOG_FILE = VersionCatalog.FILE
        public const val BUILD_FILE: String = "build.gradle.kts"
        public const val SETTINGS_FILE: String = "settings.gradle.kts"
        private const val SOURCE_DIRECTORY = "src"
        internal const val COMMON_SOURCE_SET = "commonMain"

        /**
         * The files [sync] changes, by their paths from the project's [rootDirectory], for a game whose code is in
         * [sourceDirectory], or null where the template puts it. Blocks.
         */
        public fun pathsIn(rootDirectory: File, sourceDirectory: String?): Set<String> =
            setOf(CATALOG_FILE, buildFileOf(ResourceScanner.moduleOf(rootDirectory, sourceDirectory ?: CreatorProjectSettings.DEFAULT_SOURCE_DIRECTORY)), SETTINGS_FILE)

        private fun buildFileOf(module: String) = if (module.isEmpty()) BUILD_FILE else "$module/$BUILD_FILE"

        /**
         * The source set whose code is in [sourceDirectory] (`commonMain` of `src/commonMain/kotlin`).
         */
        internal fun sourceSetOf(sourceDirectory: String) = sourceDirectory.substringBeforeLast('/', "").substringAfterLast('/')

        /**
         * The repository block that lets a project use the development builds Kubriko Creator publishes to Maven Local.
         */
        public const val MAVEN_LOCAL_REPOSITORY: String = "        mavenLocal {\n            content { includeGroup(\"io.github.pandulapeter.kubriko\") }\n        }\n"

        /**
         * The repository block that the audio plugin's desktop library needs, for the MP3 decoder it depends on.
         */
        internal const val JITPACK_REPOSITORY = "        maven(\"https://jitpack.io\") {\n            content { includeGroup(\"com.github.umjammer\") }\n        }\n"

        /**
         * Compares the numbers of two versions, ignoring what follows a dash (`0.8.1-creator` equals `0.8.1`).
         */
        public fun compareVersions(first: String, second: String): Int {
            fun numbers(version: String) = version.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
            val firstNumbers = numbers(first)
            val secondNumbers = numbers(second)
            for (index in 0 until maxOf(firstNumbers.size, secondNumbers.size)) {
                val difference = firstNumbers.getOrElse(index) { 0 } - secondNumbers.getOrElse(index) { 0 }
                if (difference != 0) return difference
            }
            return 0
        }

        /**
         * [settings] (a `settings.gradle.kts`) with the repository [block] as the first (or last) repository of its
         * dependency resolution, or without it.
         */
        internal fun withRepository(settings: String, block: String, isIncluded: Boolean, isFirst: Boolean): String {
            val hasIt = block in settings
            return when {
                isIncluded && !hasIt -> {
                    val lines = settings.lines()
                    val management = lines.indexOfFirst { it.trimStart().startsWith("dependencyResolutionManagement") }
                    val repositories = (management + 1 until lines.size).firstOrNull { lines[it].trim() == "repositories {" }
                    val indent = repositories?.let { lines[it].takeWhile(Char::isWhitespace) }
                    val end = repositories?.let { (it + 1 until lines.size).firstOrNull { index -> lines[index] == "$indent}" } }
                    val insertion = if (isFirst) repositories?.plus(1) else end
                    if (management < 0 || insertion == null) {
                        settings
                    } else {
                        (lines.take(insertion) + block.trimEnd('\n') + lines.drop(insertion)).joinToString("\n")
                    }
                }
                !isIncluded && hasIt -> settings.replace(block, "")
                else -> settings
            }
        }
    }
}

/**
 * What [KubrikoBuildFiles.sync] changed.
 *
 * @param addedArtifacts The Kubriko libraries the project started depending on.
 * @param removedArtifacts The Kubriko libraries the project no longer depends on.
 * @param previousVersion The Kubriko version the project used before, or null if it didn't change.
 * @param version The Kubriko version the project uses.
 * @param isNewerThanCreator Whether [version] is newer than Kubriko Creator's own, which the project keeps.
 * @param unavailableVersion Kubriko Creator's own version, if the project stayed on [version] because it can't be downloaded.
 * @param missingArtifacts The Kubriko libraries the code needs that Kubriko Creator found no place for in the build file, which
 *   then keeps everything as it is.
 */
public data class KubrikoBuildFileChanges(
    val addedArtifacts: List<String> = emptyList(),
    val removedArtifacts: List<String> = emptyList(),
    val previousVersion: String? = null,
    val version: String,
    val isNewerThanCreator: Boolean = false,
    val unavailableVersion: String? = null,
    val missingArtifacts: List<String> = emptyList(),
)
