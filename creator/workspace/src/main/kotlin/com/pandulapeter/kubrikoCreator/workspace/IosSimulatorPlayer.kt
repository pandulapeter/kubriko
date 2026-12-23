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

import com.pandulapeter.kubrikoCreator.actors.codegen.ManagerTypeCodeGenerator
import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.commands.RunPermission
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Plays the game on an iOS simulator: builds the Xcode project in `iosApp/` for it while it boots, installs the app,
 * and starts it with Kubriko Creator's switches as launch arguments, showing what it prints in the console until it
 * ends, the simulator shuts down, or it is stopped, which ends the app.
 *
 * @param simulators This Mac's simulators, or null if it can't build for iOS.
 * @param builds The project's builds, which Xcode's keeps waiting, since its build phase runs Gradle on the same project.
 */
internal class IosSimulatorPlayer(
    private val rootDirectory: File,
    private val simulators: () -> IosSimulators?,
    private val builds: ProjectBuilds,
    private val tools: ToolProcesses,
    private val console: ConsoleLog,
    private val ioDispatcher: CoroutineDispatcher,
    private val bootTimeoutInMilliseconds: Long = BOOT_TIMEOUT_IN_MILLISECONDS,
) {
    private val buildDirectory = File(rootDirectory, BUILD_PATH)

    /**
     * Plays the game on [target], starting in [firstScene] (its first Scene when null), calling [onUp] once it runs.
     *
     * @param permission What the game is installed with once it is built. Creator builds the app only here, for one game at a
     *   time, so it stays as it was compared until it is installed, which waits for the simulator.
     * @param takeOver Ends the game that plays until then, if any, once the new one can be installed.
     * @param onPhase Told what the start waits for besides the build.
     * @return Whether it ran and ended well; false, as the console says, if it couldn't be played or ended with an error.
     */
    suspend fun play(
        target: PlayTarget,
        firstScene: String?,
        permission: RunPermission = RunPermission.Given,
        takeOver: suspend () -> Unit = {},
        onPhase: (StartPhase?) -> Unit = {},
        onUp: () -> Unit,
    ): Boolean {
        val phases = StartPhases(console, onPhase)
        val name = target.name ?: target.id
        val udid = target.id.removePrefix(IosSimulators.PREFIX)
        val simulators = withContext(ioDispatcher) { simulators() } ?: run {
            console.append(ConsoleEntry.Status(WorkspaceStatus.IOS_XCODE_MISSING, isError = true))
            return false
        }
        val (built, _) = builtAlongside(
            build = { builds.buildAndRun(permission, build = { if (build(udid)) builtApp() else null }) { _, app -> app } },
            ready = { booted(simulators, udid, name, phases) },
        ) ?: return false
        val (app, bundleId) = built
        takeOver()
        onPhase(StartPhase(WorkspaceStatus.GAME_STARTING))
        val installed = tools.run(listOf("xcrun", "simctl", "install", udid, app.path), INSTALL_TIMEOUT_IN_MILLISECONDS)
        if (!installed.isSuccessful) {
            console.append(ConsoleEntry.Status(WorkspaceStatus.IOS_INSTALL_FAILED, isError = true, arguments = listOf(name, failureReasonOf(installed.output, installed.exitCode))))
            return false
        }
        return try {
            launch(simulators, udid, bundleId, firstScene, name, onUp)
        } catch (exception: CancellationException) {
            withContext(NonCancellable) { tools.run(listOf("xcrun", "simctl", "terminate", udid, bundleId), COMMAND_TIMEOUT_IN_MILLISECONDS) }
            throw exception
        }
    }

    /**
     * Builds the app with Xcode, which builds the game's framework through Gradle, showing its errors (Xcode's and
     * Kotlin's), or, when it names none, the end of its output, when it fails.
     */
    private suspend fun build(udid: String): Boolean {
        val tail = OutputTail()
        val errors = LinkedHashSet<String>()
        val command = listOf(
            "xcrun", "xcodebuild", "-project", File(rootDirectory, PROJECT_PATH).path, "-scheme", SCHEME, "-configuration", "Debug",
            "-sdk", "iphonesimulator", "-destination", "id=$udid", "-derivedDataPath", buildDirectory.path, "CODE_SIGNING_ALLOWED=NO", "build",
        )
        val exitCode = tools.stream(command) { line ->
            tail.add(line)
            if ("error:" in line || line.startsWith(KOTLIN_ERROR_PREFIX)) synchronized(errors) { errors += line.trim() }
        }
        if (exitCode == 0) return true
        console.append(ConsoleEntry.Status(WorkspaceStatus.BUILD_FAILED, isError = true))
        synchronized(errors) { errors.toList() }.ifEmpty { tail.toList() }.forEach { console.append(ConsoleEntry.BuildOutput(it)) }
        return false
    }

    /**
     * The app the build made with its bundle ID, or null once the console says that there is none.
     */
    private suspend fun builtApp(): Pair<File, String>? {
        val app = withContext(ioDispatcher) { newestApp() }
        val bundleId = app?.let { bundleIdOf(it) }
        if (bundleId != null) return app to bundleId
        console.append(ConsoleEntry.Status(WorkspaceStatus.IOS_APP_MISSING, isError = true, arguments = listOf(File(BUILD_PATH, PRODUCTS_PATH).path)))
        return null
    }

    /**
     * Boots the simulator if it is shut down and shows it in the Simulator app, or in DeviceHub, which takes its place in
     * Xcode 27, returning true once it is ready, or null, as the console says. When neither can be opened, the game plays
     * unseen, as the console says too.
     */
    private suspend fun booted(simulators: IosSimulators, udid: String, name: String, phases: StartPhases): Boolean? {
        val available = simulators.available() ?: run {
            console.append(ConsoleEntry.Status(WorkspaceStatus.IOS_SIMULATORS_UNREADABLE, isError = true))
            return null
        }
        val simulator = available.firstOrNull { it.udid == udid } ?: run {
            console.append(ConsoleEntry.Status(WorkspaceStatus.IOS_SIMULATOR_MISSING, isError = true, arguments = listOf(name)))
            return null
        }
        if (!simulator.isBooted) {
            phases.begin(WorkspaceStatus.IOS_SIMULATOR_BOOTING, name)
            val booted = tools.run(listOf("xcrun", "simctl", "bootstatus", udid, "-b"), bootTimeoutInMilliseconds)
            if (!booted.isSuccessful) {
                console.append(
                    if (booted.hasTimedOut) {
                        ConsoleEntry.Status(WorkspaceStatus.IOS_SIMULATOR_TIMED_OUT, isError = true, arguments = listOf(name, minutesOf(bootTimeoutInMilliseconds)))
                    } else {
                        ConsoleEntry.Status(WorkspaceStatus.IOS_SIMULATOR_NOT_BOOTED, isError = true, arguments = listOf(name, failureReasonOf(booted.output, booted.exitCode)))
                    },
                )
                return null
            }
            phases.end()
        }
        val shown = tools.run(listOf("open", "-a", "Simulator", "--args", "-CurrentDeviceUDID", udid), COMMAND_TIMEOUT_IN_MILLISECONDS)
            .takeIf { it.isSuccessful }
            ?: tools.run(DEVICE_HUB, COMMAND_TIMEOUT_IN_MILLISECONDS)
        if (!shown.isSuccessful) {
            console.append(ConsoleEntry.Status(WorkspaceStatus.IOS_SIMULATOR_NOT_SHOWN, isError = true, arguments = listOf(name, failureReasonOf(shown.output, shown.exitCode))))
        }
        return true
    }

    /**
     * The app the last build made, which is the newest one if an earlier build, under another product name, left one too.
     */
    private fun newestApp() = buildDirectory.resolve(PRODUCTS_PATH).listFiles().orEmpty().filter { it.isDirectory && it.extension == "app" }.maxByOrNull { it.lastModified() }

    private suspend fun bundleIdOf(app: File) = tools.run(listOf("/usr/bin/plutil", "-extract", "CFBundleIdentifier", "raw", "-o", "-", File(app, "Info.plist").path), COMMAND_TIMEOUT_IN_MILLISECONDS)
        .takeIf { it.isSuccessful }
        ?.output
        ?.trim()
        ?.takeIf { it.isNotEmpty() }

    /**
     * Starts the app, whose output `simctl` prints until it ends, with a line naming its process once it runs.
     *
     * @return Whether it ended well.
     */
    private suspend fun launch(simulators: IosSimulators, udid: String, bundleId: String, firstScene: String?, name: String, onUp: () -> Unit): Boolean {
        val switches = listOf("-" + ManagerTypeCodeGenerator.LOGGING_PROPERTY, "YES") +
            firstScene?.let { listOf("-" + ManagerTypeCodeGenerator.FIRST_SCENE_PROPERTY, propertyListString(it)) }.orEmpty()
        var hasStarted = false
        var hasCrashed = false
        val beforeStart = ArrayDeque<String>()
        val processLine = Regex(Regex.escape(bundleId) + """: \d+""")
        val exitCode = tools.stream(TERMINAL + listOf("xcrun", "simctl", "launch", "--console-pty", "--terminate-running-process", udid, bundleId) + switches) { raw ->
            val line = raw.trimEnd('\r')
            when {
                // simctl names the app's process once it runs, sometimes after the app's first lines.
                !hasStarted && processLine.matches(line) -> {
                    hasStarted = true
                    onUp()
                    console.append(ConsoleEntry.Status(WorkspaceStatus.IOS_GAME_STARTED, arguments = listOf(name)))
                    beforeStart.forEach { console.append(entryOf(it)) }
                    beforeStart.clear()
                }
                !hasStarted -> beforeStart.addLast(line)
                else -> console.append(entryOf(line))
            }
            if (CRASH_MARKER in line) hasCrashed = true
        }
        val failure = when {
            !hasStarted -> ConsoleEntry.Status(WorkspaceStatus.IOS_NOT_STARTED, isError = true, arguments = listOf(name, failureReasonOf(beforeStart.joinToString("\n"), exitCode)))
            simulators.available()?.none { it.udid == udid && it.isBooted } == true -> ConsoleEntry.Status(WorkspaceStatus.IOS_SIMULATOR_SHUT_DOWN, isError = true, arguments = listOf(name))
            hasCrashed -> ConsoleEntry.Status(WorkspaceStatus.IOS_GAME_CRASHED, isError = true, arguments = listOf(name))
            exitCode != 0 -> ConsoleEntry.Status(WorkspaceStatus.IOS_GAME_EXITED, isError = true, arguments = listOf(name, exitCode.toString()))
            else -> return true
        }
        console.append(failure)
        return false
    }

    private fun entryOf(line: String) = if (CRASH_MARKER in line) ConsoleEntry.BuildOutput(line) else PrintedLogs.entryOf(line)

    internal companion object {
        const val BOOT_TIMEOUT_IN_MILLISECONDS = 5 * 60_000L
        const val PROJECT_PATH = "iosApp/iosApp.xcodeproj"
        const val SCHEME = "iosApp"

        /**
         * Where Xcode builds the app for the simulator, under the project, in the output folder Kubriko Creator's watcher
         * and git leave alone.
         */
        val BUILD_PATH: String = listOf("build", "kubriko-creator", "ios-simulator").joinToString(File.separator)
        val PRODUCTS_PATH: String = listOf("Build", "Products", "Debug-iphonesimulator").joinToString(File.separator)
        private const val COMMAND_TIMEOUT_IN_MILLISECONDS = 10_000L
        private const val INSTALL_TIMEOUT_IN_MILLISECONDS = 2 * 60_000L
        private const val KOTLIN_ERROR_PREFIX = "e: "

        /**
         * Opens DeviceHub, which takes the Simulator app's place in Xcode 27.
         */
        val DEVICE_HUB = listOf("open", "-b", "com.apple.dt.Devices")

        /**
         * Runs a command in a terminal of its own, since `simctl` holds back what it prints into a pipe, the line naming
         * the app's process included, until the app ends.
         */
        val TERMINAL = listOf("script", "-q", "/dev/null")

        /**
         * What Kotlin/Native prints when the game throws an exception nothing catches.
         */
        private const val CRASH_MARKER = "Uncaught Kotlin exception"

        /**
         * [value] as a quoted property list string, since `NSUserDefaults` reads a launch argument's value as a property
         * list, which would turn `(Boss)` into an array.
         */
        fun propertyListString(value: String) = "\"" + value.replace("\\", "\\\\").replace("\"", "\\\"") + "\""
    }
}
