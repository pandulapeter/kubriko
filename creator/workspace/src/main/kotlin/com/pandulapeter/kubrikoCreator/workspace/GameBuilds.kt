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

import com.pandulapeter.kubriko.creatorSession.protocol.SessionMode
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.project.ProjectOutput
import com.pandulapeter.kubrikoCreator.session.ClassShape
import com.pandulapeter.kubrikoCreator.session.GameLaunchPreparation
import com.pandulapeter.kubrikoCreator.session.ProjectClasspath
import com.pandulapeter.kubrikoCreator.session.SessionInitScript
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.io.File

/**
 * The builds behind playing the game: the one that says how to start it, with Compose Hot Reload when the project can,
 * and those that bring a game started so up to date with the changes made while it plays ([GameReloader]).
 *
 * @param runTask Runs one of the init script's tasks with Kubriko Creator's properties, returning whether it succeeded.
 * @param heldChange Holds the changes the game may not be updated with yet.
 */
internal class GameBuilds(
    private val rootDirectory: File,
    sessions: SessionController,
    private val runTask: suspend (taskName: String, properties: Map<String, String>) -> Boolean,
    private val console: ConsoleLog,
    heldChange: HeldGameChange,
    scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    currentTimeMillis: () -> Long,
) {
    private val reloader = GameReloader(
        scope = scope,
        buildClasses = ::buildProjectClasses,
        readShapes = { withContext(ioDispatcher) { ClassShape.read(it) } },
        isGameRunning = { sessions.state.first { it !is SessionState.Starting } == SessionState.Running(SessionMode.PLAY) },
        isGamePlaying = { sessions.state.value == SessionState.Running(SessionMode.PLAY) },
        reload = { runTask(it, mapOf(MODE_PROPERTY to "reload")) },
        restartGame = sessions::restart,
        console = console,
        heldChange = heldChange,
        currentTimeMillis = currentTimeMillis,
    )

    /**
     * Builds the project's classpath for a play session, with how to start the game from it.
     */
    suspend fun prepareLaunch(): GameLaunchPreparation {
        val file = SessionInitScript.playClasspathFileOf(rootDirectory)
        if (!runTask(SessionInitScript.CLASSPATH_TASK_NAME, classpathPropertiesOf(file) + (HOT_RELOAD_PROPERTY to "true"))) return GameLaunchPreparation.Failed
        val (launch, shapes) = withContext(ioDispatcher) {
            val classpath = file.takeIf { it.isFile }?.readText()?.let(ProjectClasspath::parse)
            val launch = classpath?.launch?.let { launch ->
                classpath.hotReloadLaunch?.let { hot ->
                    hot.argumentFile.takeIf { it.isFile }?.readText()?.let { hot.applyTo(launch, it, classpath.files) }
                } ?: launch
            }
            launch to if (launch?.reloadTaskName == null) emptyMap() else ClassShape.read(classpath.ownClassFolders())
        }
        if (launch == null) {
            console.append(ConsoleEntry.Status(WorkspaceStatus.GAME_WITHOUT_MAIN_CLASS, isError = true))
            return GameLaunchPreparation.Failed
        }
        reloader.onGameStarting(launch.reloadTaskName, shapes)
        return GameLaunchPreparation.Ready(launch)
    }

    /**
     * Applies the project's changes to the game that plays, if it was started with Compose Hot Reload.
     */
    fun onCodeChanged() = reloader.onCodeChanged()

    /**
     * Builds all that a reload hands to the running game, which compiles nothing itself.
     */
    private suspend fun buildProjectClasses(): List<File>? {
        val file = SessionInitScript.reloadClasspathFileOf(rootDirectory)
        if (!runTask(SessionInitScript.CLASSPATH_TASK_NAME, classpathPropertiesOf(file) + (HOT_RELOAD_PROPERTY to "changes"))) return null
        return withContext(ioDispatcher) { file.takeIf { it.isFile }?.readText()?.let(ProjectClasspath::parse).ownClassFolders() }
    }

    private fun classpathPropertiesOf(file: File) = mapOf(MODE_PROPERTY to "classpath", "kubrikoCreatorClasspathFile" to file.absolutePath)

    private fun ProjectClasspath?.ownClassFolders(): List<File> {
        val root = rootDirectory.canonicalFile
        return this?.files.orEmpty().filter { it.isDirectory && ProjectOutput.isOwnUnderCanonicalRoot(it, root) }
    }

    private companion object {
        const val MODE_PROPERTY = "kubrikoCreatorMode"
        const val HOT_RELOAD_PROPERTY = "kubrikoCreatorHotReload"
    }
}
