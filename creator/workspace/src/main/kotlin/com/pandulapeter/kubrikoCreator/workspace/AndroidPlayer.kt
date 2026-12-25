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

import com.pandulapeter.kubrikoCreator.actors.GameStart
import com.pandulapeter.kubrikoCreator.actors.codegen.ManagerTypeCodeGenerator
import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.commands.RunPermission
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.atomic.AtomicBoolean

/**
 * Plays the game on an Android device or emulator: builds the debug app of the project's Android entry point while the device gets ready,
 * installs it, starts it with Kubriko Creator's switches, and streams what its process logs into the console until it
 * ends, the device leaves, or it is stopped, which stops the app.
 *
 * @param devices The devices of the Android SDK the project builds with, or null if there is none. Blocks.
 */
internal class AndroidPlayer(
    private val devices: () -> AndroidDevices?,
    private val builds: ProjectBuilds,
    private val tools: ToolProcesses,
    private val console: ConsoleLog,
    private val ioDispatcher: CoroutineDispatcher,
    private val pollIntervalInMilliseconds: Long = 1_000L,
    private val bootTimeoutInMilliseconds: Long = BOOT_TIMEOUT_IN_MILLISECONDS,
) {
    /**
     * Plays the game on [target], starting at [start], calling [onUp] once it runs.
     *
     * @param entryPoint What is built and started, or null for the one that is chosen by then.
     * @param permission What the game is installed with once it is built. Creator builds the app only here, for one game at a
     *   time, so it stays as it was compared until it is installed, which waits for the device.
     * @param takeOver Ends the game that plays until then, if any, once the new one can be installed.
     * @param onPhase Told what the start waits for besides the build, as the console is.
     * @return Whether it ran and ended well; false, as the console says, if it couldn't be played or ended with an error.
     */
    suspend fun play(
        target: PlayTarget,
        start: GameStart,
        entryPoint: EntryPoint? = null,
        permission: RunPermission = RunPermission.Given,
        takeOver: suspend () -> Unit = {},
        onPhase: (StartPhase?) -> Unit = {},
        onUp: () -> Unit,
    ): Boolean {
        val phases = StartPhases(console, onPhase)
        val name = target.name ?: target.id
        val devices = withContext(ioDispatcher) { devices() } ?: run {
            console.append(ConsoleEntry.Status(WorkspaceStatus.ANDROID_SDK_MISSING, isError = true))
            return false
        }
        val (app, serial) = builtAlongside(
            build = { builds.buildAndRun(permission, build = { hold -> (entryPoint ?: hold.entryPoint(EntryPoint.Kind.ANDROID))?.let { if (hold.runOwnTask(AndroidApp.buildTaskNameOf(it), it)) builtApp(it) else null } }) { _, app -> app } },
            ready = { AndroidDeviceStart(devices, tools, console, phases, pollIntervalInMilliseconds, bootTimeoutInMilliseconds).readySerialOf(target) },
        ) ?: return false
        val shell = listOf(devices.adb, "-s", serial)
        takeOver()
        try {
            if (!install(shell, app, name, phases)) return false
            val pid = launch(shell, app.applicationId, start, name) ?: return false
            onUp()
            console.append(ConsoleEntry.Status(WorkspaceStatus.ANDROID_GAME_STARTED, arguments = listOf(name)))
            return watch(devices, shell, serial, app.applicationId, pid, name)
        } catch (exception: CancellationException) {
            withContext(NonCancellable) { tools.run(shell + listOf("shell", "am", "force-stop", app.applicationId), COMMAND_TIMEOUT_IN_MILLISECONDS) }
            throw exception
        }
    }

    /**
     * The app the build made, or null once the console says that there is none.
     */
    private suspend fun builtApp(entryPoint: EntryPoint): AndroidApp? {
        val directory = AndroidApp.outputDirectoryOf(entryPoint)
        return withContext(ioDispatcher) { AndroidApp.builtBy(entryPoint) } ?: run {
            console.append(ConsoleEntry.Status(WorkspaceStatus.ANDROID_APP_MISSING, isError = true, arguments = listOf(directory.path)))
            null
        }
    }

    private suspend fun install(shell: List<String>, app: AndroidApp, name: String, phases: StartPhases): Boolean {
        phases.begin(WorkspaceStatus.ANDROID_INSTALLING, name)
        val result = tools.run(shell + listOf("install", "-r", app.file.path), INSTALL_TIMEOUT_IN_MILLISECONDS)
        if (result.isSuccessful && "Failure" !in result.output) return true
        console.append(
            if (INCOMPATIBLE_UPDATE in result.output) {
                ConsoleEntry.Status(WorkspaceStatus.ANDROID_INSTALL_INCOMPATIBLE, isError = true, arguments = listOf(name))
            } else {
                ConsoleEntry.Status(WorkspaceStatus.ANDROID_INSTALL_FAILED, isError = true, arguments = listOf(name, failureReasonOf(result.output, result.exitCode)))
            },
        )
        return false
    }

    /**
     * Starts the app afresh with Kubriko Creator's switches, returning its process ID, or null, as the console says, if it
     * couldn't be started.
     */
    private suspend fun launch(shell: List<String>, applicationId: String, start: GameStart, name: String): String? {
        fun failed(result: ToolResult): String? {
            console.append(ConsoleEntry.Status(WorkspaceStatus.ANDROID_NOT_STARTED, isError = true, arguments = listOf(name, failureReasonOf(result.output, result.exitCode))))
            return null
        }
        tools.run(shell + listOf("shell", "am", "force-stop", applicationId), COMMAND_TIMEOUT_IN_MILLISECONDS)
        val resolved = tools.run(shell + listOf("shell", "cmd", "package", "resolve-activity", "--brief", "-c", LAUNCHER_CATEGORY, applicationId), COMMAND_TIMEOUT_IN_MILLISECONDS)
        val activity = resolved.output.lines().map(String::trim).lastOrNull { it.startsWith("$applicationId/") }
        if (!resolved.isSuccessful || activity == null) return failed(resolved)
        val switches = listOf("--ez", ManagerTypeCodeGenerator.LOGGING_PROPERTY, "true") +
            start.properties.flatMap { (name, value) -> listOf("--es", name, shellQuoted(value)) }
        val started = tools.run(shell + listOf("shell", "am", "start", "-W", "-n", activity) + switches, START_TIMEOUT_IN_MILLISECONDS)
        if (!started.isSuccessful || started.output.lines().any { it.startsWith("Error") }) return failed(started)
        repeat(PID_ATTEMPTS) {
            (pidOf(shell, applicationId) as? ProcessCheck.Running)?.let { return it.pid }
            delay(pollIntervalInMilliseconds)
        }
        console.append(ConsoleEntry.Status(WorkspaceStatus.ANDROID_GAME_ENDED_AT_ONCE, isError = true, arguments = listOf(name)))
        return null
    }

    /**
     * Streams what the process [pid] logs into the console until it ends or the device leaves.
     *
     * @return Whether it ended well.
     */
    private suspend fun watch(devices: AndroidDevices, shell: List<String>, serial: String, applicationId: String, pid: String, name: String) = coroutineScope {
        val hasCrashed = AtomicBoolean(false)
        // Started before the first check, so that what the app logs before it ends is read even when it ends at once.
        val logs = launch(start = CoroutineStart.UNDISPATCHED) {
            tools.stream(shell + listOf("logcat", "-v", "tag", "--pid=$pid")) { line ->
                if (LogcatLines.isCrash(line)) hasCrashed.set(true)
                LogcatLines.entryOf(line)?.let(console::append)
            }
        }
        while (true) {
            val check = pidOf(shell, applicationId)
            if (check == ProcessCheck.Running(pid)) {
                delay(pollIntervalInMilliseconds)
                continue
            }
            if (devices.stateOf(serial) != AndroidDevices.READY) {
                logs.cancel()
                console.append(ConsoleEntry.Status(WorkspaceStatus.ANDROID_DEVICE_LEFT, isError = true, arguments = listOf(name)))
                return@coroutineScope false
            }
            if (check != ProcessCheck.Unknown) break
            delay(pollIntervalInMilliseconds)
        }
        // What the process logged last reaches the stream a moment after it ended.
        delay(pollIntervalInMilliseconds)
        logs.cancel()
        if (hasCrashed.get()) console.append(ConsoleEntry.Status(WorkspaceStatus.ANDROID_GAME_CRASHED, isError = true, arguments = listOf(name)))
        !hasCrashed.get()
    }

    /**
     * Whether the app runs, by its process ID: `pidof` prints nothing and fails when there is none, and anything else it
     * fails with (a timeout, a connection `adb` lost for a moment) says nothing about the app.
     */
    private suspend fun pidOf(shell: List<String>, applicationId: String): ProcessCheck {
        val result = tools.run(shell + listOf("shell", "pidof", applicationId), COMMAND_TIMEOUT_IN_MILLISECONDS)
        val output = result.output.trim()
        return when {
            result.isSuccessful && output.isNotEmpty() -> ProcessCheck.Running(output)
            result.exitCode == 1 && output.isEmpty() -> ProcessCheck.Gone
            else -> ProcessCheck.Unknown
        }
    }

    private sealed interface ProcessCheck {
        data class Running(val pid: String) : ProcessCheck

        data object Gone : ProcessCheck

        data object Unknown : ProcessCheck
    }

    internal companion object {
        const val BOOT_TIMEOUT_IN_MILLISECONDS = 5 * 60_000L
        private const val COMMAND_TIMEOUT_IN_MILLISECONDS = 10_000L
        private const val INSTALL_TIMEOUT_IN_MILLISECONDS = 5 * 60_000L
        private const val START_TIMEOUT_IN_MILLISECONDS = 60_000L
        private const val PID_ATTEMPTS = 10
        private const val LAUNCHER_CATEGORY = "android.intent.category.LAUNCHER"
        private const val INCOMPATIBLE_UPDATE = "INSTALL_FAILED_UPDATE_INCOMPATIBLE"

        /**
         * [value] as one argument of the device's shell, which `adb shell` hands its arguments to joined by spaces.
         */
        fun shellQuoted(value: String) = "'" + value.replace("'", "'\\''") + "'"
    }
}
