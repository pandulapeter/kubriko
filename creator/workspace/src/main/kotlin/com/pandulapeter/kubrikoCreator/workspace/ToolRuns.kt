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

import com.pandulapeter.kubrikoCreator.commands.RunPermission
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.session.GameLaunch
import com.pandulapeter.kubrikoCreator.session.GameProcess
import com.pandulapeter.kubrikoCreator.session.ProjectClasspath
import com.pandulapeter.kubrikoCreator.session.SessionInitScript
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.joinAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException

/**
 * Runs the project's own tools (a level editor, an asset converter), each in a process of its own beside the game and each
 * other, and each until it ends or is stopped. A tool isn't a game: it has no session, so nothing asks it what it is doing,
 * and what it prints shows in the console under its module's name. Used from the main thread only.
 *
 * @param permission What a run the user asked for starts with ([RunGate.permissionOnce]), given what says that it may not run.
 */
public class ToolRuns internal constructor(
    private val rootDirectory: File,
    private val builds: ProjectBuilds,
    private val runTool: suspend (launch: GameLaunch, onStarted: () -> Unit, onLine: (String) -> Unit) -> GameProcess.Exit,
    private val permission: (onRefused: () -> Unit) -> RunPermission,
    private val console: ConsoleLog,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
) {
    private val runs = mutableMapOf<String, Run>()
    private var isClosed = false
    private val _running = MutableStateFlow(emptyList<EntryPoint>())

    /**
     * The tools that run, from when they are asked for until they are gone, whatever becomes of their modules meanwhile.
     */
    public val running: StateFlow<List<EntryPoint>> = _running.asStateFlow()

    /**
     * Builds [tool] and runs it, unless it runs already.
     */
    public fun run(tool: EntryPoint) {
        launch(tool, permission { console.append(ConsoleEntry.Status(WorkspaceStatus.TOOL_CODE_CHANGED, isError = true, arguments = listOf(tool.nameIn(rootDirectory)))) })
    }

    /**
     * Runs [tool] as [run] does, but with [permission], returning whether it runs once it does or won't. One that runs already is
     * left as it is.
     */
    internal suspend fun runAndAwait(tool: EntryPoint, permission: RunPermission): Boolean {
        // One being stopped is no longer what was asked for.
        runs[tool.id]?.takeIf { !it.job.isActive }?.isGone?.await()
        return launch(tool, permission)?.hasStarted?.await() == true
    }

    private fun launch(tool: EntryPoint, permission: RunPermission): Run? {
        if (isClosed) return null
        runs[tool.id]?.let { return it }
        val hasStarted = CompletableDeferred<Boolean>()
        val job = scope.launch(start = CoroutineStart.LAZY) { buildAndRun(tool, permission, hasStarted) }
        val run = Run(job, hasStarted)
        runs[tool.id] = run
        _running.update { it + tool }
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            job.join()
            hasStarted.complete(false)
            runs -= tool.id
            _running.update { running -> running.filterNot { it.id == tool.id } }
            run.isGone.complete(Unit)
        }
        job.start()
        return run
    }

    /**
     * Stops [tool], or what builds it, if it runs.
     */
    public fun stop(tool: EntryPoint) {
        runs[tool.id]?.job?.cancel()
    }

    /**
     * Stops [tool], returning whether it ran once it is gone.
     */
    internal suspend fun stopAndAwait(tool: EntryPoint): Boolean {
        val run = runs[tool.id] ?: return false
        run.job.cancel()
        run.isGone.await()
        return true
    }

    /**
     * Stops every tool, and returns once they are gone. None runs again.
     */
    internal suspend fun closeAndJoin() {
        isClosed = true
        val stopped = runs.values.map { it.job }
        stopped.forEach { it.cancel() }
        stopped.joinAll()
    }

    private suspend fun buildAndRun(tool: EntryPoint, permission: RunPermission, hasStarted: CompletableDeferred<Boolean>) {
        val name = tool.nameIn(rootDirectory)
        try {
            val exit = coroutineScope {
                builds.buildAndRun(
                    permission = permission,
                    build = { hold -> launchOf(tool, name, hold) },
                    run = { _, launch -> start(launch, name, hasStarted) },
                )?.await()
            } ?: return
            console.append(
                if (exit.isSuccessful) {
                    ConsoleEntry.Status(WorkspaceStatus.TOOL_ENDED, arguments = listOf(name))
                } else {
                    ConsoleEntry.Status(WorkspaceStatus.TOOL_FAILED, isError = true, arguments = listOf(name, exit.exitCode.toString()))
                },
            )
        } catch (exception: IOException) {
            console.append(ConsoleEntry.Status(WorkspaceStatus.TOOL_NOT_STARTED, isError = true, arguments = listOf(name, exception.message ?: exception.toString())))
        }
    }

    private suspend fun launchOf(tool: EntryPoint, name: String, hold: BuildHold): GameLaunch? {
        val file = SessionInitScript.toolClasspathFileOf(rootDirectory)
        val properties = mapOf("kubrikoCreatorMode" to "tool", "kubrikoCreatorClasspathFile" to file.absolutePath)
        if (!hold.runTask(SessionInitScript.CLASSPATH_TASK_NAME, properties, tool)) return null
        val launch = withContext(ioDispatcher) { file.takeIf { it.isFile }?.readText()?.let(ProjectClasspath::parse)?.launch }
        if (launch == null) console.append(ConsoleEntry.Status(WorkspaceStatus.TOOL_WITHOUT_MAIN_CLASS, isError = true, arguments = listOf(name)))
        return launch?.copy(isSession = false)
    }

    /**
     * Starts [launch], returning once it runs from its own copy of the classes, which the next build doesn't change.
     */
    private suspend fun CoroutineScope.start(launch: GameLaunch, name: String, hasStarted: CompletableDeferred<Boolean>): Deferred<GameProcess.Exit> {
        val isStarted = CompletableDeferred<Unit>()
        val exit = async {
            runTool(
                launch,
                {
                    console.append(ConsoleEntry.Status(WorkspaceStatus.TOOL_STARTED, arguments = listOf(name)))
                    hasStarted.complete(true)
                    isStarted.complete(Unit)
                },
                { line -> console.append(PrintedLogs.entryOf(line).let { if (it.source == null) it.copy(source = name) else it }) },
            )
        }
        exit.invokeOnCompletion { isStarted.complete(Unit) }
        isStarted.await()
        return exit
    }

    /**
     * @param hasStarted Whether the tool started, once it did or won't.
     */
    private class Run(val job: Job, val hasStarted: Deferred<Boolean>) {
        /**
         * Completes once nothing of it is left and the tool may run again.
         */
        val isGone = CompletableDeferred<Unit>()
    }
}
