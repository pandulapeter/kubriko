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
import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.testing.blockingTest
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import com.pandulapeter.kubrikoCreator.workspace.FakeToolProcesses.Companion.failed
import com.pandulapeter.kubrikoCreator.workspace.FakeToolProcesses.Companion.ok
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeout
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class IosSimulatorPlayerTest {
    private val root = testDirectory()
    private val tools = FakeToolProcesses()
    private val console = ConsoleLog()
    private var canBuildIos = true
    private val projectBuilds = FakeProjectBuilds(templateEntryPoints(root))
    private val target = PlayTarget(id = "ios-simulator:U1", kind = PlayTarget.Kind.IOS, name = "iPhone 16 (iOS 18.2)")
    private val app = File(root, "build/kubriko-creator/ios-simulator/_iosApp/Build/Products/Debug-iphonesimulator/Game.app")
    private val build = "xcodebuild -project ${File(root, "iosApp/iosApp.xcodeproj").path} -scheme iosApp -configuration Debug -sdk iphonesimulator " +
        "-destination id=U1 -derivedDataPath ${File(root, "build/kubriko-creator/ios-simulator/_iosApp").path} CODE_SIGNING_ALLOWED=NO build"
    private val launch = "-q /dev/null xcrun simctl launch --console-pty --terminate-running-process U1 com.example.mygame -kubriko.creator.logging YES"

    private val statuses get() = console.lines.value.entries.filterIsInstance<ConsoleEntry.Status>().map { it.text }

    private fun player() = IosSimulatorPlayer(
        rootDirectory = root,
        simulators = { if (canBuildIos) IosSimulators(tools) else null },
        builds = projectBuilds,
        tools = tools,
        console = console,
        ioDispatcher = Dispatchers.IO,
        bootTimeoutInMilliseconds = 60_000,
    )

    private fun simulator(state: String) = ok("""{ "devices": { "com.apple.CoreSimulator.SimRuntime.iOS-18-2": [{ "udid": "U1", "isAvailable": true, "state": "$state", "name": "iPhone 16" }] } }""")

    init {
        tools.answer("-a Simulator --args -CurrentDeviceUDID U1", ok(""))
    }

    private fun builds() {
        tools.stream(build, listOf("** BUILD SUCCEEDED **"), keepsRunning = false)
        app.mkdirs()
        tools.answer("-extract CFBundleIdentifier raw -o - ${File(app, "Info.plist").path}", ok("com.example.mygame\n"))
        tools.answer("simctl install U1 ${app.path}", ok(""))
    }

    @Test
    fun aShutDownSimulatorBootsWhileTheGameBuildsThenItIsInstalledStartedAndShownUntilItEnds() = blockingTest {
        tools.answer("simctl list devices available --json", simulator("Shutdown"), simulator("Booted"))
        tools.answer("simctl bootstatus U1 -b", ok("Device already booted, nothing to do.\n"))
        builds()
        tools.stream("$launch -kubriko.creator.scene \"(levels)/it's \\\"1\\\"\" -kubriko.creator.beat \"FeedTheDucks\"", listOf("2026-11-03 20:01:54.789 Game[4321:5460775] early\r", "com.example.mygame: 4321\r", "[Ball] Hit a brick\r", "plain", "com.example.mygame: 99"), keepsRunning = false)
        var isUp = false
        val phases = mutableListOf<StartPhase?>()
        var hadBuiltOnly = false
        val takeOver: suspend () -> Unit = { hadBuiltOnly = tools.commands.any { "xcodebuild" in it } && tools.commands.none { "install" in it } }
        assertTrue(player().play(target, start = GameStart(scene = "(levels)/it's \"1\"", beat = "FeedTheDucks"), takeOver = takeOver, onPhase = { phases += it }) { isUp = true })
        assertTrue(hadBuiltOnly, "the game that plays goes on until the new one is built, and ends before that is installed")
        assertEquals(listOf(StartPhase(WorkspaceStatus.IOS_SIMULATOR_BOOTING, listOf("iPhone 16 (iOS 18.2)")), null, StartPhase(WorkspaceStatus.GAME_STARTING)), phases)
        assertEquals(1, projectBuilds.holdCount)
        assertTrue(isUp)
        assertTrue(tools.ran("-a Simulator --args -CurrentDeviceUDID U1"))
        assertContains(console.lines.value.entries, ConsoleEntry.Log(message = "Hit a brick", source = "Ball", isImportant = true))
        assertContains(console.lines.value.entries, ConsoleEntry.Log(message = "plain", source = null, isImportant = false))
        assertEquals(
            listOf("2026-11-03 20:01:54.789 Game[4321:5460775] early", "Hit a brick", "plain", "com.example.mygame: 99"),
            console.lines.value.entries.filterIsInstance<ConsoleEntry.Log>().map { it.message },
        )
        assertEquals(listOf(WorkspaceStatus.IOS_SIMULATOR_BOOTING, WorkspaceStatus.IOS_GAME_STARTED), statuses)
    }

    @Test
    fun theSchemeOfAnXcodeProjectAnywhereIsBuiltInAFolderOfItsOwn() = blockingTest {
        val project = File(root, "app/ios/iosApp/iosApp.xcodeproj")
        val tesselar = entryPoint(EntryPoint.Kind.IOS, ":app:ios", root, variant = "[iOS] Tesselar", xcodeProject = project)
        tools.answer("simctl list devices available --json", simulator("Booted"))
        assertFalse(IosSimulatorPlayer(root, { IosSimulators(tools) }, FakeProjectBuilds(listOf(tesselar)), tools, console, Dispatchers.IO).play(target, start = GameStart()) {})
        val command = tools.commands.single { "xcodebuild" in it }
        assertEquals(project.path, command[command.indexOf("-project") + 1])
        assertEquals("[iOS] Tesselar", command[command.indexOf("-scheme") + 1])
        assertEquals(File(root, "build/kubriko-creator/ios-simulator/app_ios__iOS__Tesselar").path, command[command.indexOf("-derivedDataPath") + 1])
    }

    @Test
    fun aBootedSimulatorIsUsedAsItIs() = blockingTest {
        tools.answer("simctl list devices available --json", simulator("Booted"))
        builds()
        tools.stream(launch, listOf("com.example.mygame: 4321"), keepsRunning = false)
        assertTrue(player().play(target, start = GameStart()) {})
        assertFalse(tools.ran("simctl bootstatus U1 -b"))
    }

    @Test
    fun stoppingTheGameEndsTheApp() = blockingTest {
        tools.answer("simctl list devices available --json", simulator("Booted"))
        builds()
        tools.stream(launch, listOf("com.example.mygame: 4321"))
        val isUp = CompletableDeferred<Unit>()
        val playing = launch { player().play(target, start = GameStart()) { isUp.complete(Unit) } }
        withTimeout(5_000) { isUp.await() }
        playing.cancelAndJoin()
        assertEquals(listOf("xcrun", "simctl", "terminate", "U1", "com.example.mygame"), tools.commands.last())
    }

    @Test
    fun aGameThatMayNoLongerStartOnceItIsBuiltIsNotInstalled() = blockingTest {
        tools.answer("simctl list devices available --json", simulator("Booted"))
        builds()
        assertFalse(player().play(target, start = GameStart(), permission = FakeRunPermission { tools.commands.none { "xcodebuild" in it } }) {})
        assertEquals(1, projectBuilds.holdCount)
        assertFalse(tools.commands.any { "install" in it })
    }

    @Test
    fun aFailedBuildShowsItsErrorsAndNothingIsInstalled() = blockingTest {
        tools.answer("simctl list devices available --json", simulator("Booted"))
        tools.stream(build, listOf("noise", "/game/Game.kt:3: error: Unresolved reference", "** BUILD FAILED **"), keepsRunning = false, exitCode = 65)
        assertFalse(player().play(target, start = GameStart()) {})
        assertEquals(WorkspaceStatus.BUILD_FAILED, statuses.last())
        assertEquals(listOf(ConsoleEntry.BuildOutput("/game/Game.kt:3: error: Unresolved reference")), console.lines.value.entries.filterIsInstance<ConsoleEntry.BuildOutput>())
        assertFalse(tools.commands.any { "install" in it })
    }

    @Test
    fun aSimulatorThatIsGoneOrDoesntBootSaysSoAndStopsTheBuild() = blockingTest {
        val buildCancelled = CompletableDeferred<Unit>()
        tools.answer("simctl list devices available --json", ok("""{ "devices": {} }"""))
        val slowBuild = object : ToolProcesses by tools {
            override suspend fun stream(command: List<String>, onLine: (String) -> Unit): Int? {
                if ("xcodebuild" !in command) return tools.stream(command, onLine)
                try {
                    awaitCancellation()
                } finally {
                    buildCancelled.complete(Unit)
                }
            }
        }
        val player = IosSimulatorPlayer(root, { IosSimulators(slowBuild) }, FakeProjectBuilds(templateEntryPoints(root)), slowBuild, console, Dispatchers.IO)
        assertFalse(withTimeout(5_000) { player.play(target, start = GameStart()) {} })
        assertTrue(buildCancelled.isCompleted)
        tools.answer("simctl list devices available --json", simulator("Shutdown"))
        tools.answer("simctl bootstatus U1 -b", ToolResult(exitCode = null, output = "", hasTimedOut = true), failed("Unable to boot the Simulator.\n"))
        assertFalse(withTimeout(5_000) { player.play(target, start = GameStart()) {} })
        assertFalse(withTimeout(5_000) { player.play(target, start = GameStart()) {} })
        tools.answer("simctl list devices available --json", failed("CoreSimulatorService connection became invalid"))
        assertFalse(withTimeout(5_000) { player.play(target, start = GameStart()) {} })
        assertEquals(
            listOf(
                WorkspaceStatus.IOS_SIMULATOR_MISSING,
                WorkspaceStatus.IOS_SIMULATOR_BOOTING,
                WorkspaceStatus.IOS_SIMULATOR_TIMED_OUT,
                WorkspaceStatus.IOS_SIMULATOR_BOOTING,
                WorkspaceStatus.IOS_SIMULATOR_NOT_BOOTED,
                WorkspaceStatus.IOS_SIMULATORS_UNREADABLE,
            ),
            statuses.filter { it != WorkspaceStatus.BUILDING },
        )
        assertEquals(listOf("iPhone 16 (iOS 18.2)", "5"), console.lines.value.entries.filterIsInstance<ConsoleEntry.Status>().first { it.text == WorkspaceStatus.IOS_SIMULATOR_TIMED_OUT }.arguments)
        assertEquals(listOf("iPhone 16 (iOS 18.2)", "Unable to boot the Simulator."), console.lines.value.entries.filterIsInstance<ConsoleEntry.Status>().first { it.text == WorkspaceStatus.IOS_SIMULATOR_NOT_BOOTED }.arguments)
    }

    @Test
    fun aMissingAppARefusedInstallOrAnAppThatDoesntStartSaysWhy() = blockingTest {
        tools.answer("simctl list devices available --json", simulator("Booted"))
        tools.stream(build, emptyList(), keepsRunning = false)
        assertFalse(player().play(target, start = GameStart()) {})
        builds()
        tools.answer("simctl install U1 ${app.path}", failed("An error was encountered processing the command (code=22):\nFailed to install the app\n"))
        assertFalse(player().play(target, start = GameStart()) {})
        tools.answer("simctl install U1 ${app.path}", ok(""))
        tools.stream(launch, listOf("An error was encountered processing the command (code=4):", "The request was denied by service delegate"), keepsRunning = false)
        assertFalse(player().play(target, start = GameStart()) {})
        assertEquals(
            listOf(WorkspaceStatus.IOS_APP_MISSING, WorkspaceStatus.IOS_INSTALL_FAILED, WorkspaceStatus.IOS_NOT_STARTED),
            console.lines.value.entries.filterIsInstance<ConsoleEntry.Status>().filter { it.isError }.map { it.text },
        )
        assertEquals("The request was denied by service delegate", console.lines.value.entries.filterIsInstance<ConsoleEntry.Status>().last().arguments.last())
    }

    @Test
    fun aCrashOrASimulatorThatShutsDownEndsTheGameWithAnError() = blockingTest {
        tools.answer("simctl list devices available --json", simulator("Booted"))
        builds()
        tools.stream(launch, listOf("com.example.mygame: 4321", "Uncaught Kotlin exception: kotlin.IllegalStateException: Boom"), keepsRunning = false)
        assertFalse(player().play(target, start = GameStart()) {})
        tools.answer("simctl list devices available --json", simulator("Booted"), simulator("Shutdown"))
        tools.stream(launch, listOf("com.example.mygame: 4321"), keepsRunning = false)
        assertFalse(player().play(target, start = GameStart()) {})
        assertContains(console.lines.value.entries, ConsoleEntry.BuildOutput("Uncaught Kotlin exception: kotlin.IllegalStateException: Boom"))
        assertEquals(
            listOf(WorkspaceStatus.IOS_GAME_CRASHED, WorkspaceStatus.IOS_SIMULATOR_SHUT_DOWN),
            console.lines.value.entries.filterIsInstance<ConsoleEntry.Status>().filter { it.isError }.map { it.text },
        )
    }

    @Test
    fun aGameThatEndsWithAnExitCodeSaysSoButAListThatFailsAfterwardsIsntAShutDown() = blockingTest {
        tools.answer("simctl list devices available --json", simulator("Booted"), failed("timed out"))
        builds()
        tools.stream(launch, listOf("com.example.mygame: 4321"), keepsRunning = false)
        assertTrue(player().play(target, start = GameStart()) {})
        tools.answer("simctl list devices available --json", simulator("Booted"))
        tools.stream(launch, listOf("com.example.mygame: 4321"), keepsRunning = false, exitCode = 134)
        assertFalse(player().play(target, start = GameStart()) {})
        assertEquals(listOf("iPhone 16 (iOS 18.2)", "134"), console.lines.value.entries.filterIsInstance<ConsoleEntry.Status>().single { it.isError }.arguments)
        assertEquals(WorkspaceStatus.IOS_GAME_EXITED, statuses.last())
    }

    @Test
    fun deviceHubShowsTheGameWithoutTheSimulatorAppAndTheConsoleSaysWhenNeitherOpens() = blockingTest {
        tools.answer("simctl list devices available --json", simulator("Booted"))
        builds()
        tools.answer("-a Simulator --args -CurrentDeviceUDID U1", failed("Unable to find application named 'Simulator'\n"))
        tools.answer("-b com.apple.dt.Devices", ok(""))
        tools.stream(launch, listOf("com.example.mygame: 4321"), keepsRunning = false)
        assertTrue(player().play(target, start = GameStart()) {})
        assertTrue(tools.ran("-b com.apple.dt.Devices"))
        assertTrue(console.lines.value.entries.none { it is ConsoleEntry.Status && it.text == WorkspaceStatus.IOS_SIMULATOR_NOT_SHOWN })
        tools.answer("-b com.apple.dt.Devices", failed("Unable to find application named 'Simulator'\n"))
        assertTrue(player().play(target, start = GameStart()) {})
        val notShown = console.lines.value.entries.filterIsInstance<ConsoleEntry.Status>().single { it.text == WorkspaceStatus.IOS_SIMULATOR_NOT_SHOWN }
        assertEquals(listOf("iPhone 16 (iOS 18.2)", "Unable to find application named 'Simulator'"), notShown.arguments)
    }

    @Test
    fun theNewestAppIsInstalled() = blockingTest {
        tools.answer("simctl list devices available --json", simulator("Booted"))
        builds()
        File(app.parentFile, "Old.app").apply { mkdirs() }.setLastModified(app.lastModified() - 60_000)
        tools.answer("-extract CFBundleIdentifier raw -o - ${File(app.parentFile, "Old.app/Info.plist").path}", ok("com.example.old\n"))
        tools.stream(launch, listOf("com.example.mygame: 4321"), keepsRunning = false)
        assertTrue(player().play(target, start = GameStart()) {})
        assertTrue(tools.ran("simctl install U1 ${app.path}"))
    }

    @Test
    fun aSceneReachesTheAppAsAPropertyListString() {
        assertEquals("\"levels/1-1\"", IosSimulatorPlayer.propertyListString("levels/1-1"))
        assertEquals("\"(Boss) \\\\ \\\"x\\\"\"", IosSimulatorPlayer.propertyListString("(Boss) \\ \"x\""))
    }

    @Test
    fun withoutXcodeNothingIsPlayed() = blockingTest {
        canBuildIos = false
        assertFalse(player().play(target, start = GameStart()) {})
        assertEquals(listOf(WorkspaceStatus.IOS_XCODE_MISSING), statuses)
        assertTrue(tools.commands.isEmpty())
    }
}
