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

import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.actors.store.SavedNamesFile
import com.pandulapeter.kubrikoCreator.foundation.ATOMIC_WRITE_SUFFIX
import com.pandulapeter.kubrikoCreator.scenes.SceneDescriptions
import com.pandulapeter.kubrikoCreator.screenplay.PageNaming
import com.pandulapeter.kubrikoCreator.screenplay.ScreenplaySettings
import com.pandulapeter.kubrikoCreator.sprites.SpriteFolderStore
import com.pandulapeter.kubrikoCreator.sprites.SpritePalette
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Notices files changing in a project, so that edits made in IntelliJ, or by git, show up in Kubriko Creator. It
 * compares every file's length and modification time once per [intervalInMilliseconds], which is cheap for a game's
 * files and works the same on every platform (unlike the JDK's file watching, which polls slowly on macOS anyway).
 * A file Kubriko Creator itself wrote since the last look ([ownWrites]) counts as changed only if it isn't as Creator left it.
 *
 * @param hiddenDirectory Creator's own generated code, relative to [rootDirectory], whose changes are left out.
 * @param since How the files were before anything was read from them, which the first look is compared with: without it, what
 *   changes between that reading and the first look is never reported.
 */
public class ProjectWatcher(
    private val rootDirectory: File,
    private val hiddenDirectory: String?,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val intervalInMilliseconds: Long = 1_000,
    private val ownWrites: OwnWrites = OwnWrites(),
    since: ProjectSnapshot? = null,
) {
    private var previous = since

    /**
     * Starts watching, calling [onChange] with the areas that changed and the snapshot that found them, and
     * [onRootPresence] whenever the project's folder goes away (deleted, or moved elsewhere) or comes back. While it is
     * gone nothing is compared, so its files don't count as deleted, and the first look after it came back compares with
     * the last one before it went.
     */
    public fun start(
        onRootPresence: (isPresent: Boolean) -> Unit = {},
        onChange: (changes: Set<ProjectChange>, snapshot: ProjectSnapshot) -> Unit,
    ): AutoCloseable {
        val job = scope.launch {
            var wasPresent = true
            while (isActive) {
                try {
                    val last = previous
                    var changes = emptySet<ProjectChange>()
                    val current = withContext(ioDispatcher) {
                        // A folder that went away during the walk would leave a snapshot missing files that are only elsewhere.
                        val walked = if (ProjectRoot.isPresent(rootDirectory)) snapshot(rootDirectory, hiddenDirectory, ownWrites.generation).takeIf { ProjectRoot.isPresent(rootDirectory) } else null
                        if (walked != null) previous = walked
                        if (last != null && walked != null) changes = changedAreas(last, walked, writtenSince(last.ownWriteGeneration)) { File(rootDirectory, it).isFile }
                        walked
                    }
                    if ((current != null) != wasPresent) {
                        wasPresent = current != null
                        onRootPresence(wasPresent)
                    }
                    if (current != null && changes.isNotEmpty()) onChange(changes, current)
                } catch (exception: Throwable) {
                    if (exception is CancellationException) throw exception
                    coroutineContext[CoroutineExceptionHandler]?.handleException(coroutineContext, exception)
                }
                delay(intervalInMilliseconds)
            }
        }
        return AutoCloseable { job.cancel() }
    }

    /**
     * What Creator wrote since its writes reached [generation], by its path from the project's root.
     */
    private fun writtenSince(generation: Long): Map<String, OwnWrites.Record> {
        val root = rootDirectory.absoluteFile
        return ownWrites.recordedSince(generation)
            .filterKeys { it.startsWith(root) }
            .mapKeys { (file, _) -> file.relativeTo(root).invariantSeparatorsPath }
            .filterKeys { hiddenDirectory == null || !it.startsWith("$hiddenDirectory/") }
    }

    public companion object {
        /**
         * The stamp of every file in an area or in the resource tree, by its path relative to [rootDirectory], read after
         * Creator's own writes reached [ownWriteGeneration].
         */
        public fun snapshot(rootDirectory: File, hiddenDirectory: String?, ownWriteGeneration: Long = 0): ProjectSnapshot {
            val stamps = HashMap<String, FileStamp>()
            ProjectTree.walkWithStamps(rootDirectory, hiddenDirectory = hiddenDirectory) { path, stamp ->
                if (areaOf(path) != null || ResourceScanner.classify(path) != null) stamps[path] = stamp
            }
            return ProjectSnapshot(stamps, ownWriteGeneration)
        }

        /**
         * The areas with a file that was added, removed, resized, or modified between [previous] and [current], or, for one
         * Kubriko Creator itself wrote since [previous] ([written]), after Creator left it. One it wrote after [current] was begun
         * waits for the next look, since nothing tells whether this one saw it, and one it left to the watcher
         * ([OwnWrites.recordForWatcher]) counts even if it is as it was. Of the files nothing reads ([ProjectChange.OTHER_FILES])
         * only which there are counts, since other tools and the game itself may keep writing one.
         *
         * @param exists Whether there is a file at a path no walk found, which then isn't gone: on a disk that ignores case it is
         *   the one found by its new name, no walk goes there, or it is back and new to the next look.
         */
        internal fun changedAreas(
            previous: ProjectSnapshot,
            current: ProjectSnapshot,
            written: Map<String, OwnWrites.Record> = emptyMap(),
            exists: (path: String) -> Boolean = { false },
        ): Set<ProjectChange> {
            val changes = HashSet<ProjectChange>()
            fun check(path: String) {
                val own = written[path]
                if (own != null && own.generation > current.ownWriteGeneration) return
                val stamp = current.stamps[path] ?: if (exists(path)) return else FileStamp.MISSING
                val before = own?.stamp ?: previous.stamps[path] ?: FileStamp.MISSING
                val isReportedAnyway = own != null && own.stamp == null
                if (stamp == before && !isReportedAnyway) return
                areaOf(path)?.takeIf { it != ProjectChange.OTHER_FILES || stamp == FileStamp.MISSING || before == FileStamp.MISSING }?.let(changes::add)
            }
            current.stamps.keys.forEach(::check)
            previous.stamps.keys.forEach { if (it !in current.stamps) check(it) }
            written.keys.forEach { if (it !in current.stamps && it !in previous.stamps) check(it) }
            return changes
        }

        /**
         * The root project's settings files, whose `include` lines make modules too.
         */
        private val SETTINGS_FILES = setOf("settings.gradle.kts", "settings.gradle")

        /**
         * What the files telling the apps of an Xcode project end in, which the project can start as it can its modules' own.
         */
        private val XCODE_FILES = listOf(".xcodeproj/project.pbxproj", ".xcscheme")

        /**
         * Where IntelliJ shares run configurations, which name the entry points and start them in other ways. Those in `.idea/` aren't watched, as IntelliJ
         * writes there all the time.
         */
        private const val RUN_CONFIGURATIONS_FOLDER = ".run/"

        internal fun areaOf(path: String) = when {
            path.endsWith(ATOMIC_WRITE_SUFFIX) -> null
            path == BlockTypeStore.SETTINGS_FILE -> ProjectChange.SETTINGS
            path == GradlePropertiesFile.NAME -> ProjectChange.GAME_SETTINGS
            path == EntryPointSettings.FILE || (path.startsWith(RUN_CONFIGURATIONS_FOLDER) && path.endsWith(".xml")) -> ProjectChange.ENTRY_POINTS
            path == SceneDescriptions.FILE -> ProjectChange.SCENE_DESCRIPTIONS
            path.startsWith(".kubriko/actors/") || path.startsWith(".kubriko/managers/") || path.startsWith(DefinitionPaths.CONVERTED_DIRECTORY + "/") ||
                path == SavedNamesFile.FILE || DefinitionKinds.all.any { it.holds(path) } ->
                ProjectChange.BLOCK_TYPE_DEFINITIONS
            path.startsWith(SpriteFolderStore.DIRECTORY + "/") || path == SpritePalette.FILE -> ProjectChange.SPRITE_FOLDERS
            path.startsWith(FontFolderStore.DIRECTORY + "/") -> ProjectChange.FONT_FOLDERS
            ResourceScanner.classify(path) == ResourceGroup.SCENES -> ProjectChange.SCENES
            path.startsWith(PageNaming.FOLDER + "/") || path == ScreenplaySettings.FILE -> ProjectChange.SCREENPLAY
            ResourceScanner.isDocument(path) -> ProjectChange.DOCUMENTS
            ResourceScanner.isBuildFile(path) || path in SETTINGS_FILES || path == VersionCatalog.FILE || XCODE_FILES.any(path::endsWith) -> ProjectChange.MODULES
            path.startsWith("src/") || "/src/" in path -> ProjectChange.SOURCES
            ".kubriko" !in path.split('/') && ResourceScanner.classify(path) == ResourceGroup.OTHER -> ProjectChange.OTHER_FILES
            else -> null
        }
    }
}
