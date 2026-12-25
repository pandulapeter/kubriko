/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(EditorMutation::class)

package com.pandulapeter.kubrikoCreator.workspace

import com.pandulapeter.kubriko.creatorSession.protocol.SessionMode
import com.pandulapeter.kubrikoCreator.actors.GameStart
import com.pandulapeter.kubrikoCreator.commands.PlayTarget
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.template.GameTarget
import com.pandulapeter.kubrikoCreator.template.GameTargets
import com.pandulapeter.kubrikoCreator.template.NewProjectRequest
import com.pandulapeter.kubrikoCreator.template.ProjectGenerator
import com.pandulapeter.kubrikoCreator.template.TargetChange
import com.pandulapeter.kubrikoCreator.template.TargetHost
import com.pandulapeter.kubrikoCreator.testing.FakeProjectBuild
import com.pandulapeter.kubrikoCreator.testing.blockingTest
import com.pandulapeter.kubrikoCreator.testing.testAndroidVersions
import com.pandulapeter.kubrikoCreator.testing.testConfiguration
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import com.pandulapeter.kubrikoCreator.workspace.FakeToolProcesses.Companion.ok
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import java.io.File
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class WorkspaceDevicePlayTest {
    private val directory = ProjectGenerator(testConfiguration(), wrapperInstaller = { _, _, _ -> }, startVersionControl = { _, _ -> })
        .create(NewProjectRequest(name = "My Game", packageName = "com.example.mygame", parentDirectory = testDirectory()))
    private val sdk = testDirectory().also { File(it, "platforms").mkdirs() }
    private val targets = GameTargets(
        directory,
        testAndroidVersions,
        object : TargetHost {
            override fun androidSdk(rootDirectory: File) = sdk
            override val canBuildIos = true
        },
    )
    private val build = FakeProjectBuild()
    private val tools = FakeToolProcesses()
    private val scope = CoroutineScope(Dispatchers.Default + Job())
    private val phone = PlayTarget(id = "android:R58M12345", kind = PlayTarget.Kind.ANDROID, name = "Pixel 7")

    @AfterTest
    fun tearDown() {
        scope.cancel()
    }

    private fun controller() = workspaceController(
        project = CreatorProject(rootDirectory = directory, name = "My Game"),
        parentScope = scope,
        ioDispatcher = Dispatchers.IO,
        build = build,
        targets = targets,
        tools = tools,
    )

    private fun turnOn(target: GameTarget) = assertTrue(targets.apply(assertIs<TargetChange.Proposed>(targets.change(target, isOn = true))))

    /**
     * Has the phone run the app, which building the project leaves where Gradle would.
     */
    private fun connectPhone() {
        tools.answer("devices -l", ok("List of devices attached\nR58M12345 device usb:1-1 model:Pixel_7\n"))
        val apk = File(directory, "androidApp/build/outputs/apk/debug/androidApp-debug.apk").apply { parentFile.mkdirs() }.also { it.writeText("apk") }
        File(apk.parentFile, "output-metadata.json").writeText("""{ "variantName": "debug", "applicationId": "com.example.mygame", "elements": [{ "outputFile": "androidApp-debug.apk" }] }""")
        tools.answer("-s R58M12345 install -r ${apk.path}", ok("Success\n"))
        tools.answer("-s R58M12345 shell cmd package resolve-activity --brief -c android.intent.category.LAUNCHER com.example.mygame", ok("com.example.mygame/.MainActivity\n"))
        tools.answer("-s R58M12345 shell am start -W -n com.example.mygame/.MainActivity --ez kubriko.creator.logging true", ok("Status: ok\n"))
        tools.answer("-s R58M12345 shell pidof com.example.mygame", ok("4321\n"))
    }

    @Test
    fun aProjectBuiltForAndroidListsItsDevicesAndPlaysOnOneUntilItIsStopped() = blockingTest {
        turnOn(GameTarget.ANDROID)
        connectPhone()
        val controller = controller()
        assertEquals(listOf(PlayTarget.DESKTOP, PlayTarget.WEB, phone), controller.playing.playTargets.refresh().available)
        controller.playing.play(start = GameStart(), target = phone)
        while (build.runs.isEmpty()) delay(10)
        assertEquals(":androidApp:assembleDebug", build.currentRun.taskPath)
        build.currentRun.finish(isSuccessful = true)
        assertEquals(SessionState.Running(SessionMode.PLAY, phone), controller.playing.sessionState.first { it is SessionState.Running })
        controller.playing.stop()
        controller.playing.sessionState.first { it == SessionState.Idle }
        // The game counts as stopped at once, and the app is ended on the phone after that.
        while (tools.commands.count { it.drop(1).joinToString(" ") == "-s R58M12345 shell am force-stop com.example.mygame" } < 2) delay(10)
    }

    private suspend fun WorkspaceController.agentWritesCode() = agentWrites(File(directory, "src/Extra.kt"), "fun extra() = Unit\n")

    /**
     * Allows the game that waits to start, which nothing of was installed until then.
     */
    private suspend fun WorkspaceController.allowOnceItWaits() {
        playing.gameStartWait.first { it != null }
        assertFalse(tools.commands.any { "install" in it })
        playing.runWaitingCode()
    }

    @Test
    fun aGameForAPhoneWaitsUntilWhatAnAgentWroteDuringItsBuildIsAllowed() = blockingTest {
        turnOn(GameTarget.ANDROID)
        connectPhone()
        val controller = controller()
        controller.playing.play(start = GameStart(), target = phone)
        while (build.runs.isEmpty()) delay(10)
        controller.agentWritesCode()
        build.currentRun.finish(isSuccessful = true)
        controller.allowOnceItWaits()
        while (build.runs.size < 2) delay(10)
        build.currentRun.finish(isSuccessful = true)
        controller.playing.sessionState.first { it is SessionState.Running }
        assertEquals(1, tools.commands.count { "install" in it })
        controller.playing.stop()
    }

    @Test
    fun aGameForASimulatorWaitsUntilWhatAnAgentWroteDuringItsBuildIsAllowed() = blockingTest {
        turnOn(GameTarget.IOS)
        val products = File(directory, "build/kubriko-creator/ios-simulator/_iosApp")
        val app = File(products, "${IosSimulatorPlayer.PRODUCTS_PATH}/Game.app").apply { mkdirs() }
        tools.answer(
            "simctl list devices available --json",
            ok("""{ "devices": { "com.apple.CoreSimulator.SimRuntime.iOS-18-2": [{ "udid": "U1", "isAvailable": true, "state": "Booted", "name": "iPhone 16" }] } }"""),
        )
        tools.answer("-a Simulator --args -CurrentDeviceUDID U1", ok(""))
        tools.answer("-extract CFBundleIdentifier raw -o - ${File(app, "Info.plist").path}", ok("com.example.mygame\n"))
        tools.answer("simctl install U1 ${app.path}", ok(""))
        val xcodeBuild = "xcodebuild -project ${File(directory, "iosApp/iosApp.xcodeproj").path} -scheme iosApp -configuration Debug -sdk iphonesimulator " +
            "-destination id=U1 -derivedDataPath ${products.path} CODE_SIGNING_ALLOWED=NO build"
        tools.stream(xcodeBuild, listOf("** BUILD SUCCEEDED **"), keepsRunning = false)
        tools.stream("-q /dev/null xcrun simctl launch --console-pty --terminate-running-process U1 com.example.mygame -kubriko.creator.logging YES", listOf("com.example.mygame: 4321"))
        val controller = controller()
        var builds = 0
        tools.onStream = { command -> if ("xcodebuild" in command && ++builds == 1) controller.agentWritesCode() }
        controller.playing.play(start = GameStart(), target = PlayTarget(id = "ios-simulator:U1", kind = PlayTarget.Kind.IOS, name = "iPhone 16 (iOS 18.2)"))
        controller.allowOnceItWaits()
        controller.playing.sessionState.first { it is SessionState.Running }
        assertEquals(2, builds)
        assertEquals(1, tools.commands.count { "install" in it })
        controller.playing.stop()
    }

    @Test
    fun androidsDevicesAreListedOnlyWhileTheProjectIsBuiltForAndroid() = blockingTest {
        tools.answer("devices -l", ok("List of devices attached\nR58M12345 device usb:1-1 model:Pixel_7\n"))
        assertEquals(listOf(PlayTarget.DESKTOP, PlayTarget.WEB), controller().playing.playTargets.refresh().available)
        assertTrue(tools.commands.isEmpty())
    }

    @Test
    fun iosSimulatorsAreListedOnlyWhileTheProjectIsBuiltForIos() = blockingTest {
        tools.answer(
            "simctl list devices available --json",
            ok("""{ "devices": { "com.apple.CoreSimulator.SimRuntime.iOS-18-2": [{ "udid": "U1", "isAvailable": true, "state": "Shutdown", "name": "iPhone 16" }] } }"""),
        )
        val controller = controller()
        assertEquals(listOf(PlayTarget.DESKTOP, PlayTarget.WEB), controller.playing.playTargets.refresh().available)
        assertEquals(setOf(PlayTarget.Kind.DESKTOP, PlayTarget.Kind.WEB), controller.playing.playTargets.refresh().configured)
        turnOn(GameTarget.IOS)
        assertEquals(setOf(PlayTarget.Kind.DESKTOP, PlayTarget.Kind.WEB, PlayTarget.Kind.IOS), controller.playing.playTargets.refresh().configured)
        assertEquals(
            listOf(PlayTarget.DESKTOP, PlayTarget.WEB, PlayTarget(id = "ios-simulator:U1", kind = PlayTarget.Kind.IOS, name = "iPhone 16 (iOS 18.2)", isVirtual = true)),
            controller.playing.playTargets.refresh().available,
        )
    }

    @Test
    fun aSimulatorMadeInCreatorIsChosenForPlay() = blockingTest {
        turnOn(GameTarget.IOS)
        tools.answer(
            "simctl list devices available --json",
            ok("""{ "devices": { "com.apple.CoreSimulator.SimRuntime.iOS-27-2": [{ "udid": "6F1E2C3A-9B8D-4E5F-A1B2-C3D4E5F60718", "isAvailable": true, "state": "Shutdown", "name": "My Phone" }] } }"""),
        )
        tools.answer("simctl create My Phone com.apple.CoreSimulator.SimDeviceType.iPhone-18-Pro com.apple.CoreSimulator.SimRuntime.iOS-27-2", ok(SimctlRecordings.CREATED))
        val listing = CompletableDeferred<Unit>()
        tools.onRun = { command -> if ("devices" in command) listing.await() }
        val controller = controller()
        val created = controller.playing.iosSimulatorSetup.create(
            name = "My Phone",
            deviceType = IosDeviceType("com.apple.CoreSimulator.SimDeviceType.iPhone-18-Pro", "iPhone 18 Pro"),
            runtime = IosRuntime("com.apple.CoreSimulator.SimRuntime.iOS-27-2", "iOS 27.2", "24B8117", emptySet()),
        )
        val target = assertIs<IosSimulatorCreation.Created>(created).target
        listing.complete(Unit)
        assertTrue(target in controller.playing.playTargets.targets.first { it.chosen == target }.available)
    }
}
