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
import com.pandulapeter.kubrikoCreator.gradle.CompilationMode
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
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
 * @param areBuildFilesChanged Whether an agent changed the project's build files since the user last allowed code to run.
 */
internal class CreatorTaskRunner(
    private val rootDirectory: File,
    private val build: ProjectBuild,
    private val entryPoints: EntryPointChoice,
    private val incrementalCompilation: IncrementalCompilationPolicy,
    private val console: ConsoleLog,
    private val awaitWrites: suspend () -> UnsavedWrites?,
    private val currentTimeMillis: () -> Long,
    private val areBuildFilesChanged: suspend () -> Boolean = { false },
) : ProjectBuilds {
    /**
     * Keeps builds from overlapping each other, since one that starts while another runs needs a Gradle daemon of its own.
     * Asking Gradle for the entry points needs one too, so builds wait for [entryPoints] while they hold it. It is also held
     * until what a build made is compared and read ([buildAndRun]), so nothing that holds the change lock may wait for it.
     */
    private val buildLock = Mutex()
    private val _runningBuilds = MutableStateFlow(0)

    /**
     * How many builds the console reports are running or waiting for another, so the user can tell the game is being
     * built: the silent warm-up doesn't count.
     */
    val runningBuilds: StateFlow<Int> = _runningBuilds.asStateFlow()

    /**
     * One hold of [buildLock], counted among the [runningBuilds] from when it is asked for until what it builds is built.
     */
    private inner class Hold : BuildHold {
        private val isCounted = AtomicBoolean(true)

        init {
            _runningBuilds.update { it + 1 }
        }

        override fun onBuilt() {
            if (isCounted.compareAndSet(true, false)) _runningBuilds.update { it - 1 }
        }

        override suspend fun runTask(taskName: String, properties: Map<String, String>, entryPoint: EntryPoint?): Boolean {
            val desktop = entryPoint ?: entryPoint(EntryPoint.Kind.DESKTOP) ?: return false
            return runBuild(desktop, taskName, properties, reportsTime = taskName == SessionInitScript.CLASSPATH_TASK_NAME)
        }

        override suspend fun runOwnTask(taskName: String, entryPoint: EntryPoint) = runBuild(entryPoint, taskName, properties = emptyMap(), reportsTime = false)

        override suspend fun entryPoint(kind: EntryPoint.Kind): EntryPoint? {
            if (kind == EntryPoint.Kind.DESKTOP) return findOrReport { awaitDesktop() }
            val found = findOrReport { await(kind) } ?: return null
            return found.chosen[kind] ?: null.also { console.append(ConsoleEntry.Status(WorkspaceStatus.ENTRY_POINT_MISSING, isError = true)) }
        }

        override suspend fun reportBuildChanges() = areBuildFilesChanged().also { areChanged ->
            if (areChanged) console.append(ConsoleEntry.Status(WorkspaceStatus.BUILD_FILES_CHANGED))
        }
    }

    override suspend fun <T> holding(block: suspend (BuildHold) -> T): T {
        val hold = Hold()
        try {
            console.append(ConsoleEntry.Status(WorkspaceStatus.BUILDING))
            return buildLock.withLock {
                console.startBuild()
                awaitChanges()
                block(hold)
            }
        } finally {
            hold.onBuilt()
        }
    }

    /**
     * Waits for the changes made so far, those made while another build ran included, so that none is written while this one
     * compiles, and says which couldn't be.
     */
    private suspend fun awaitChanges() {
        awaitWrites()?.let { unsaved ->
            console.append(
                when (val subjects = unsaved.subjects) {
                    null -> ConsoleEntry.Status(WorkspaceStatus.BUILDING_WITH_UNWRITTEN_GENERATED_CODE, isError = true, arguments = listOf(unsaved.reason))
                    else -> ConsoleEntry.Status(WorkspaceStatus.BUILDING_WITH_UNSAVED_TYPES, isError = true, arguments = listOf(subjects, unsaved.reason))
                },
            )
        }
    }

    private suspend fun runBuild(entryPoint: EntryPoint, taskName: String, properties: Map<String, String>, reportsTime: Boolean): Boolean {
        var startTime = 0L
        val outputTail = OutputTail()
        val hasReportedProblems = AtomicBoolean(false)
        val isSuccessful = incrementalCompilation.build { mode ->
            startTime = currentTimeMillis()
            build.run(
                taskPath = entryPoint.taskPathOf(taskName),
                arguments = argumentsOf(entryPoint, properties, mode),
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
     * What [find] finds of the entry points, or null once the console says why it can't.
     */
    private suspend fun <T : Any> findOrReport(find: suspend EntryPointChoice.() -> T): T? = try {
        entryPoints.find()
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
     * What the project can start, asking Gradle where it hasn't been, or null once the console says why it can't tell.
     */
    suspend fun awaitEntryPoints(): EntryPoints? = entryPoints.known ?: buildLock.withLock { findOrReport { await() } }

    /**
     * What the project can start, once Gradle has named it for whatever needs it, without asking for it.
     */
    suspend fun awaitKnownEntryPoints(): EntryPoints = entryPoints.entryPoints.filterNotNull().first()

    /**
     * Compiles one generated file next to the project's code, without a word in the console, so that Kotlin's compile
     * daemon runs and is warm before the first change: the build at opening starts it only when something needed
     * compiling, and a cold one makes the first change take seconds longer.
     */
    suspend fun warmUpCompiler() {
        buildLock.withLock {
            val desktop = try {
                entryPoints.awaitDesktop()
            } catch (exception: CancellationException) {
                throw exception
            } catch (_: Exception) {
                return
            }
            build.run(
                taskPath = desktop.taskPathOf(SessionInitScript.WARM_UP_TASK_NAME),
                arguments = argumentsOf(desktop, mapOf("kubrikoCreatorMode" to "warmUp"), incrementalCompilation.incrementalMode()),
                onEvent = {},
            )
        }
    }

    /**
     * What Gradle builds [entryPoint] with: the user's own arguments first, so that none of them replaces one of Kubriko Creator's.
     */
    private fun argumentsOf(entryPoint: EntryPoint, properties: Map<String, String>, mode: CompilationMode) =
        entryPoint.setup?.gradleArguments.orEmpty() + SessionInitScript.gradleArguments(properties, mode)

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
