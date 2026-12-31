/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.foundation.CreatorConfiguration
import com.pandulapeter.kubrikoCreator.foundation.CreatorLibraries
import com.pandulapeter.kubrikoCreator.gradle.EntryPointFinder
import com.pandulapeter.kubrikoCreator.gradle.GradleProjectConnection
import com.pandulapeter.kubrikoCreator.gradle.ProjectInspectionException
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlocksLibrary
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.project.FileStamp
import com.pandulapeter.kubrikoCreator.project.InterruptedWrites
import com.pandulapeter.kubrikoCreator.project.KubrikoBuildFiles
import com.pandulapeter.kubrikoCreator.project.OwnWrites
import com.pandulapeter.kubrikoCreator.project.ProjectFormat
import com.pandulapeter.kubrikoCreator.project.ProjectFormatStatus
import com.pandulapeter.kubrikoCreator.project.ProjectInspector
import com.pandulapeter.kubrikoCreator.project.ProjectLock
import com.pandulapeter.kubrikoCreator.project.ProjectProblem
import com.pandulapeter.kubrikoCreator.project.ProjectSnapshot
import com.pandulapeter.kubrikoCreator.project.ProjectWatcher
import com.pandulapeter.kubrikoCreator.project.ResourceScanner
import com.pandulapeter.kubrikoCreator.project.UnreadableProjectFileException
import com.pandulapeter.kubrikoCreator.sceneRuntime.ClassLoaderEntryPointLoader
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneRuntimeSetup
import com.pandulapeter.kubrikoCreator.session.GameProcess
import com.pandulapeter.kubrikoCreator.session.SessionInitScript
import com.pandulapeter.kubrikoCreator.session.SessionServer
import com.pandulapeter.kubrikoCreator.template.GameTargets
import com.pandulapeter.kubrikoCreator.template.KubrikoAvailability
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * Opens a workspace through the project's own Gradle build, without waiting for Gradle: only the project's files are
 * read, and the desktop module is asked from Gradle in the background, for the first build to wait for if it must.
 * That first build starts right away, in the background too, so that the Gradle daemon is warm and the project's
 * classes are loaded by the time a Scene is opened. The session server and the watcher run in the workspace's own scope,
 * and an opening that fails closes everything it started. The project is locked before anything is written
 * ([ProjectLock]), so a project another Kubriko Creator has open is refused.
 *
 * @param configuration The Kubriko version and repositories Creator bundles.
 * @param loadCreatorLibraries The libraries Creator runs with, which the app bundles into its resources.
 * @param myBlocks The user's own Blocks, which every workspace shares.
 * @param formatOf The format of the project in a folder, which is brought up to date before it opens.
 */
public class GradleWorkspaceOpener(
    private val configuration: CreatorConfiguration,
    private val loadCreatorLibraries: () -> Map<String, String> = CreatorLibraries::load,
    private val isKubrikoAvailable: (String) -> Boolean = KubrikoAvailability.of(configuration),
    private val myBlocks: MyBlocksLibrary = MyBlocksLibrary.default(),
    private val formatOf: (File) -> ProjectFormat = { ProjectFormat(it, configuration.kubrikoVersion) },
) : WorkspaceOpener {

    override suspend fun open(directory: File, scope: CoroutineScope): WorkspaceController {
        if (!withContext(Dispatchers.IO) { ProjectInspector.isGradleProject(directory) }) throw ProjectInspectionException(ProjectProblem.NOT_A_GRADLE_PROJECT)
        val lock = withContext(Dispatchers.IO) { ProjectLock.acquire(directory) } ?: throw ProjectInspectionException(ProjectProblem.OPEN_ELSEWHERE)
        try {
            return openLocked(directory, scope, lock)
        } catch (exception: Throwable) {
            withContext(NonCancellable + Dispatchers.IO) { lock.close() }
            throw exception
        }
    }

    private suspend fun openLocked(directory: File, scope: CoroutineScope, lock: ProjectLock): WorkspaceController {
        val project = withContext(Dispatchers.IO) { CreatorProject(rootDirectory = directory, name = ProjectInspector.nameOf(directory)) }
        val ownWrites = OwnWrites()
        val creatorLibraries = withContext(Dispatchers.IO) { loadCreatorLibraries() }
        var settingsBeforeReading = withContext(Dispatchers.IO) { FileStamp.of(File(directory, BlockTypeStore.SETTINGS_FILE)) }
        val projectFormat = formatOf(directory)
        val formatStatus = try {
            withContext(Dispatchers.IO) {
                // A migration's own change of the settings is no one else's, unless someone changed them before it.
                projectFormat.prepare { before, after -> if (before == settingsBeforeReading) settingsBeforeReading = after }
            }
        } catch (exception: UnreadableProjectFileException) {
            throw ProjectInspectionException(exception.reason, exception.arguments)
        } catch (_: IOException) {
            throw ProjectInspectionException(ProjectProblem.FORMAT_NOT_UPGRADED_ON_OPEN)
        }
        if (formatStatus !is ProjectFormatStatus.ReadOnly) withContext(Dispatchers.IO) { InterruptedWrites.cleanUp(directory, isAlone = lock.isHeld) }
        val blockTypeStore = withContext(Dispatchers.IO) {
            openBlockTypeStore(directory, ownWrites, formatStatus)?.also { if (formatStatus !is ProjectFormatStatus.ReadOnly && lock.isHeld) it.cleanUpInterruptedChanges() }
        }
        // Let go of once the watcher has it, since what starts the watching is kept for as long as the workspace.
        var filesBeforeReading: ProjectSnapshot? = withContext(Dispatchers.IO) { ProjectWatcher.snapshot(directory, blockTypeStore?.generatedPath, ownWrites.generation) }
            .let { it.copy(stamps = it.stamps + (BlockTypeStore.SETTINGS_FILE to settingsBeforeReading)) }
        val gameProcess = GameProcess(directory, SessionInitScript.playDirectoryOf(directory))
        return openWorkspace(scope) { opening ->
            val connection = opening.track(GradleProjectConnection(directory))
            WorkspaceController(
                project = project,
                processes = ProjectProcesses(
                    build = connection,
                    sessionChannel = opening.track(SessionServer(opening.scope)),
                    runGame = gameProcess::run,
                    runTool = { launch, onStarted, onLine -> gameProcess.run(launch, emptyMap(), onStarted, onLine) },
                    findEntryPoints = { EntryPointFinder.entryPointsOf(connection) },
                    projectLock = lock,
                ),
                parentScope = scope,
                workspaceScope = opening.scope,
                files = WorkspaceFiles(
                    ownWrites = ownWrites,
                    scanResources = { root, snapshot -> ResourceScanner.scan(root, hiddenDirectory = blockTypeStore?.generatedPath, snapshot = snapshot) },
                    startWatching = { onChange, onRootPresence ->
                        val watcher = ProjectWatcher(directory, blockTypeStore?.generatedPath, opening.scope, Dispatchers.IO, ownWrites = ownWrites, since = filesBeforeReading)
                        filesBeforeReading = null
                        opening.track(watcher.start(onRootPresence, onChange))
                    },
                    targets = GameTargets(directory, configuration.android),
                ),
                blockTypeSetup = blockTypeStore?.let { store ->
                    BlockTypesSetup(
                        repository = store,
                        generatedPath = store.generatedPath,
                        scenePath = store.scenePath,
                        syncBuildFiles = KubrikoBuildFiles(directory, configuration.kubrikoVersion, configuration.useMavenLocal, store.codeLocation.sourceDirectory, isKubrikoAvailable, ownWrites)::sync,
                        myBlocks = myBlocks,
                        writeDelayInMilliseconds = WRITE_DELAY_IN_MILLISECONDS,
                    )
                },
                sceneRuntime = SceneRuntimeSetup(
                    creatorKubrikoVersion = configuration.kubrikoVersion,
                    creatorLibraries = creatorLibraries,
                    entryPointLoader = ClassLoaderEntryPointLoader(directory),
                ),
                initialFormatStatus = formatStatus,
                projectFormat = projectFormat,
            ).also { it.sceneEditing.prepare() }
        }
    }

    internal companion object {
        /**
         * The type store of the project in [directory], refusing the project when its settings can't be read, unless it
         * is [ProjectFormatStatus.ReadOnly]: a newer Kubriko Creator may have changed what they hold, and such a project is
         * only browsed, built, and played, which needs no store.
         */
        fun openBlockTypeStore(directory: File, ownWrites: OwnWrites, formatStatus: ProjectFormatStatus): BlockTypeStore? = try {
            BlockTypeStore.open(directory, ownWrites)
        } catch (exception: UnreadableProjectFileException) {
            if (formatStatus !is ProjectFormatStatus.ReadOnly) throw ProjectInspectionException(exception.reason, exception.arguments)
            null
        }

        /**
         * How long changes wait to be written together with the next ones, which typing into a field makes many of.
         */
        private const val WRITE_DELAY_IN_MILLISECONDS = 100L
    }
}
