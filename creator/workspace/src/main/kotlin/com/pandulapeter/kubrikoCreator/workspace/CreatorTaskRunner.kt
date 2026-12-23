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

import com.pandulapeter.kubrikoCreator.actors.store.UnsavedWrites
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.gradle.GradleBuildEvent
import com.pandulapeter.kubrikoCreator.gradle.IncrementalCompilationPolicy
import com.pandulapeter.kubrikoCreator.gradle.ProjectBuild
import com.pandulapeter.kubrikoCreator.gradle.ProjectInspectionException
import com.pandulapeter.kubrikoCreator.project.ProjectProblem
import com.pandulapeter.kubrikoCreator.session.SessionInitScript
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Runs Kubriko Creator's init script tasks in the game's module, reporting how they went in the console.
 *
 * @param awaitWrites Returns once every change made so far is written, which a build waits for, or writing them failed; what
 *   isn't on disk then, which the build goes ahead without, or null if everything is.
 */
internal class CreatorTaskRunner(
    private val rootDirectory: File,
    private val build: ProjectBuild,
    private val gameModule: GameModuleChoice,
    private val incrementalCompilation: IncrementalCompilationPolicy,
    private val console: ConsoleLog,
    private val awaitWrites: suspend () -> UnsavedWrites?,
    private val currentTimeMillis: () -> Long,
) {
    /**
     * Keeps builds from overlapping each other, since one that starts while another runs needs a Gradle daemon of its own.
     * Asking Gradle for the game's module needs one too, so builds wait for [gameModule] while they hold it.
     */
    private val buildLock = Mutex()
    private val _runningBuilds = MutableStateFlow(0)

    /**
     * How many builds the console reports are running or waiting for another, so the user can tell the game is being
     * built: the silent warm-up doesn't count.
     */
    val runningBuilds: StateFlow<Int> = _runningBuilds.asStateFlow()

    /**
     * Runs one of the init script's tasks in the game's module with Kubriko Creator's [properties], reporting
     * compiler errors (or, when the build reports none, the end of its output) in the console.
     *
     * @return Whether the build succeeded.
     */
    suspend fun run(taskName: String, properties: Map<String, String>): Boolean = runBuild(
        properties = properties,
        reportsTime = taskName == SessionInitScript.CLASSPATH_TASK_NAME,
    ) { modulePath -> taskPathOf(modulePath, taskName) }

    /**
     * Runs the task at [taskPath] (in any of the project's modules), as [run] does.
     */
    suspend fun runAt(taskPath: String): Boolean = runBuild(properties = emptyMap(), reportsTime = false) { taskPath }

    /**
     * Runs a build Kubriko Creator doesn't run through Gradle itself (Xcode's, whose build phase runs Gradle), as [run]
     * runs its own: once the changes made so far are written, and never alongside another build of the classpath.
     */
    suspend fun <T> runOutside(build: suspend () -> T): T = counted {
        announceBuild()
        buildLock.withLock {
            console.startBuild()
            build()
        }
    }

    private suspend fun <T> counted(block: suspend () -> T): T {
        _runningBuilds.update { it + 1 }
        try {
            return block()
        } finally {
            _runningBuilds.update { it - 1 }
        }
    }

    /**
     * Says that the project is being built, which may wait for the build that runs, and waits for the changes made so far.
     */
    private suspend fun announceBuild() {
        console.append(ConsoleEntry.Status(WorkspaceStatus.BUILDING))
        awaitWrites()?.let { unsaved ->
            console.append(
                when (val subjects = unsaved.subjects) {
                    null -> ConsoleEntry.Status(WorkspaceStatus.BUILDING_WITH_UNWRITTEN_GENERATED_CODE, isError = true, arguments = listOf(unsaved.reason))
                    else -> ConsoleEntry.Status(WorkspaceStatus.BUILDING_WITH_UNSAVED_TYPES, isError = true, arguments = listOf(subjects, unsaved.reason))
                },
            )
        }
    }

    private suspend fun runBuild(properties: Map<String, String>, reportsTime: Boolean, taskPathIn: (modulePath: String) -> String): Boolean =
        counted { buildWith(properties, reportsTime, taskPathIn) }

    private suspend fun buildWith(properties: Map<String, String>, reportsTime: Boolean, taskPathIn: (modulePath: String) -> String): Boolean {
        announceBuild()
        var startTime = 0L
        val outputTail = OutputTail()
        val hasReportedProblems = AtomicBoolean(false)
        suspend fun runBuild(modulePath: String) = incrementalCompilation.build { mode ->
            startTime = currentTimeMillis()
            build.run(
                taskPath = taskPathIn(modulePath),
                arguments = SessionInitScript.gradleArguments(properties, mode),
                onEvent = { event ->
                    when (event) {
                        is GradleBuildEvent.Output -> outputTail.add(event.line)
                        is GradleBuildEvent.NotStopped ->
                            console.append(ConsoleEntry.Status(WorkspaceStatus.BUILD_NOT_STOPPED, isError = true, arguments = listOf(event.timeout.inWholeSeconds.toString())))
                        is GradleBuildEvent.Problem -> {
                            hasReportedProblems.set(true)
                            console.append(event.toConsoleEntry())
                        }
                    }
                },
            )
        }
        val isSuccessful = buildLock.withLock {
            console.startBuild()
            runBuild(findGameModule() ?: return false)
        }
        if (!isSuccessful) {
            console.append(ConsoleEntry.Status(WorkspaceStatus.BUILD_FAILED, isError = true))
            if (!hasReportedProblems.get()) outputTail.toList().forEach { console.append(ConsoleEntry.BuildOutput(it)) }
        }
        if (isSuccessful && reportsTime) {
            console.append(ConsoleEntry.Status(WorkspaceStatus.BUILT, arguments = listOf(secondsSince(startTime))))
        }
        return isSuccessful
    }

    /**
     * The game's module, or null once the console says why there is none.
     */
    private suspend fun findGameModule(): String? = try {
        gameModule.await()
    } catch (exception: ProjectInspectionException) {
        console.append(ConsoleEntry.Status(exception.reason, isError = true))
        null
    } catch (exception: CancellationException) {
        throw exception
    } catch (_: Exception) {
        console.append(ConsoleEntry.Status(ProjectProblem.NOT_A_GRADLE_PROJECT, isError = true))
        null
    }

    /**
     * The Gradle path of the game's module, asked from Gradle, never alongside a build, only if it hasn't named it yet.
     */
    suspend fun gameModulePath(): String = knownGameModulePath() ?: buildLock.withLock { gameModule.await() }

    /**
     * The Gradle path of the game's module, or null while Gradle hasn't named it.
     */
    private fun knownGameModulePath(): String? = gameModule.modules.value?.chosen

    /**
     * The Gradle path of the game's module, once Gradle has named it for whatever needs it, without asking for it.
     */
    suspend fun awaitKnownGameModulePath(): String = gameModule.modules.filterNotNull().first().chosen

    /**
     * Compiles one generated file next to the project's code, without a word in the console, so that Kotlin's compile
     * daemon runs and is warm before the first change: the build at opening starts it only when something needed
     * compiling, and a cold one makes the first change take seconds longer.
     */
    suspend fun warmUpCompiler() {
        buildLock.withLock {
            val modulePath = try {
                gameModule.await()
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                return
            }
            build.run(
                taskPath = taskPathOf(modulePath, SessionInitScript.WARM_UP_TASK_NAME),
                arguments = SessionInitScript.gradleArguments(mapOf("kubrikoCreatorMode" to "warmUp"), incrementalCompilation.incrementalMode()),
                onEvent = {},
            )
        }
    }

    private fun taskPathOf(modulePath: String, taskName: String) = if (modulePath == ":") ":$taskName" else "$modulePath:$taskName"

    private fun GradleBuildEvent.Problem.toConsoleEntry(): ConsoleEntry.Problem {
        val path = file?.let { file ->
            // Gradle may name the files of a project opened through a link by their real path.
            val root = listOf(rootDirectory, rootDirectory.canonicalFile).firstOrNull(file::startsWith)
            if (root == null) file else file.relativeTo(root)
        }?.invariantSeparatorsPath
        return ConsoleEntry.Problem(
            message = message,
            location = path?.let { listOfNotNull(it, line, column).joinToString(":") },
            path = path,
            line = line,
            column = column,
        )
    }

    private fun secondsSince(startTime: Long) = ((currentTimeMillis() - startTime) / 100 / 10f).toString()
}
