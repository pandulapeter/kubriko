/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.project

import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.assertWritesAreItsOwn
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.template.GameTarget
import com.pandulapeter.kubrikoCreator.template.GameTargets
import com.pandulapeter.kubrikoCreator.template.NewProjectRequest
import com.pandulapeter.kubrikoCreator.template.ProjectGenerator
import com.pandulapeter.kubrikoCreator.template.TargetChange
import com.pandulapeter.kubrikoCreator.template.TargetHost
import com.pandulapeter.kubrikoCreator.template.TargetProblem
import com.pandulapeter.kubrikoCreator.testing.testAndroidVersions
import com.pandulapeter.kubrikoCreator.testing.testConfiguration
import kotlinx.coroutines.test.runTest
import org.junit.Assume.assumeFalse
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull

class TargetCommandsTest {
    private val parentDirectory = createTempDirectory().toFile()
    private val root = ProjectGenerator(testConfiguration(), wrapperInstaller = { _, _, _ -> }, startVersionControl = { _, _ -> })
        .create(NewProjectRequest(name = "My Game", packageName = "com.example.mygame", parentDirectory = parentDirectory))
    private val sdk = File(parentDirectory, "sdk").apply { File(this, "platforms").mkdirs() }
    private val targets = GameTargets(
        root,
        testAndroidVersions,
        object : TargetHost {
            override fun androidSdk(rootDirectory: File) = sdk

            override val canBuildIos = true
        },
    )

    @AfterTest
    fun tearDown() {
        parentDirectory.deleteRecursively()
    }

    @Test
    fun turningATargetOnIsUndoneByTurningItOff() = runTest {
        val context = commandContext(rootDirectory = root, targets = targets)
        context.assertWritesAreItsOwn {
            context.assertRoundTrip(Invocation(SetTarget, SetTarget.Input(GameTarget.ANDROID, isOn = true))) {
                listOf("build.gradle.kts", "settings.gradle.kts", "gradle/libs.versions.toml").map { File(root, it).readText() }
            }
        }
        assertContains(File(root, "androidApp/build.gradle.kts").readText(), "alias(libs.plugins.android.application)")
    }

    @Test
    fun onlyTheChangeThatWasShownIsMade() = runTest {
        val context = commandContext(rootDirectory = root, targets = targets)
        val shown = shownId()
        File(root, "settings.gradle.kts").appendText("// Changed by the AI.\n")
        assertEquals(Rejection(TargetProblem.CHANGED_SINCE_SHOWN, "android"), SetTarget.apply(context, SetTarget.Input(GameTarget.ANDROID, isOn = true, changeId = shown)).failure)
        assertEquals(newBuild(), File(root, "build.gradle.kts").readText())
        val again = shownId()
        assertNull(SetTarget.apply(context, SetTarget.Input(GameTarget.ANDROID, isOn = true, changeId = again)).failure)
    }

    @Test
    fun aChangeThatTurningBackWouldntRevertCantBeUndone() = runTest {
        val context = commandContext(rootDirectory = root, targets = targets)
        SetTarget.apply(context, SetTarget.Input(GameTarget.ANDROID, isOn = true))
        val build = File(root, "build.gradle.kts")
        build.writeText(build.readText().replace("        androidResources.enable = true\n", "        androidResources.enable = true\n        lint { abortOnError = false }\n"))
        val off = SetTarget.apply(context, SetTarget.Input(GameTarget.ANDROID, isOn = false))
        assertNull(off.failure)
        assertNull(off.inverse)
        assertEquals(true, off.isRewritingFiles)
    }

    @Test
    fun whatCantBeChangedIsRejected() = runTest {
        assertEquals(Rejection(TargetProblem.DESKTOP_ALWAYS_ON), SetTarget.validate(commandContext(rootDirectory = root, targets = targets), desktopOff))
        assertEquals(Rejection(TargetProblem.CHANGED_BY_HAND, "android"), SetTarget.validate(commandContext(rootDirectory = root), SetTarget.Input(GameTarget.ANDROID, isOn = true)))
        val applied = SetTarget.apply(commandContext(rootDirectory = root, targets = targets), SetTarget.Input(GameTarget.WEB, isOn = true))
        assertEquals(Rejection(TargetProblem.ALREADY_ON, "web"), applied.failure)
    }

    @Test
    fun theXcodeProjectFollowsTheApplicationId() = runTest {
        val context = commandContext(rootDirectory = root, targets = targets)
        SetTarget.apply(context, SetTarget.Input(GameTarget.IOS, isOn = true))
        val refused = SetProjectSettings.apply(context, SetProjectSettings.Input(applicationId = "com.example.my_game"))
        assertEquals(Rejection(TargetProblem.APPLICATION_ID_NOT_FOR_IOS, "com.example.my_game"), refused.failure)
        assertNull(SetProjectSettings.apply(context, SetProjectSettings.Input(applicationId = "com.example.other")).failure)
        assertEquals("PRODUCT_BUNDLE_IDENTIFIER=com.example.other\n", File(root, "iosApp/Configuration/Config.xcconfig").readText())
    }

    /**
     * An application ID iOS wouldn't take, and an Xcode project of another one, may both have been written by hand.
     */
    @Test
    fun theXcodeProjectGetsItsOwnApplicationIdBack() = runTest {
        val context = commandContext(rootDirectory = root, targets = targets)
        SetTarget.apply(context, SetTarget.Input(GameTarget.IOS, isOn = true))
        val properties = File(root, "gradle.properties")
        properties.writeText(properties.readText().replace(Regex("game.applicationId=.*"), "game.applicationId=com.example.my_game"))
        val configuration = File(root, "iosApp/Configuration/Config.xcconfig")
        configuration.writeText("// Signing\nPRODUCT_BUNDLE_IDENTIFIER = com.example.beta\nTEAM_ID=\n")
        val invocation = Invocation(SetProjectSettings, SetProjectSettings.Input(applicationId = "com.example.other"))
        val (_, changed) = context.assertRoundTrip(invocation) { properties.readText() to configuration.readText() }
        assertEquals("// Signing\nPRODUCT_BUNDLE_IDENTIFIER=com.example.other\nTEAM_ID=\n", changed)
    }

    /**
     * The game's identity is in two files, of which only `gradle.properties` can be written here.
     */
    @Test
    fun settingsWhoseXcodeProjectCantBeWrittenStayAsTheyWere() = runTest {
        val context = commandContext(rootDirectory = root, targets = targets)
        SetTarget.apply(context, SetTarget.Input(GameTarget.IOS, isOn = true))
        val executor = CommandExecutor(context, testScope())
        fun changing(name: String, applicationId: String) = Invocation(SetProjectSettings, SetProjectSettings.Input(name = name, applicationId = applicationId))
        assertIs<CommandOutcome.Success>(executor.execute(changing("First", "com.example.first")))
        val configuration = File(root, "iosApp/Configuration/Config.xcconfig")
        fun settings() = File(root, "gradle.properties").readText() to configuration.readText()
        val first = settings()
        val locked = configuration.parentFile
        locked.setWritable(false)
        try {
            assumeFalse("the folder still takes new files", runCatching { File(locked, "probe").createNewFile() }.getOrDefault(false))
            assertIs<CommandOutcome.Rejected>(executor.execute(changing("Second", "com.example.second")))
            assertEquals(first, settings())
            assertIs<CommandOutcome.Rejected>(executor.step(isUndo = true))
            assertEquals(first, settings())
        } finally {
            locked.setWritable(true)
        }
        assertIs<CommandOutcome.Success>(executor.step(isUndo = true), "The step stays, since nothing changed.")
        assertContains(settings().first, "game.name=My Game\n")
        assertContains(settings().second, "PRODUCT_BUNDLE_IDENTIFIER=com.example.mygame\n")
    }

    @Test
    fun aTargetWhoseFilesCantBeWrittenStaysOnUntilItsUndoCanBeMade() = runTest {
        val executor = CommandExecutor(commandContext(rootDirectory = root, targets = targets), testScope())
        fun files() = listOf("build.gradle.kts", "settings.gradle.kts", "gradle/libs.versions.toml").map { File(root, it).readText() }
        val off = files()
        assertIs<CommandOutcome.Success>(executor.execute(Invocation(SetTarget, SetTarget.Input(GameTarget.ANDROID, isOn = true))))
        val on = files()
        val locked = File(root, "gradle")
        locked.setWritable(false)
        try {
            assumeFalse("the folder still takes new files", runCatching { File(locked, "probe").createNewFile() }.getOrDefault(false))
            assertIs<CommandOutcome.Rejected>(executor.step(isUndo = true))
            assertEquals(on, files())
        } finally {
            locked.setWritable(true)
        }
        assertIs<CommandOutcome.Success>(executor.step(isUndo = true))
        assertEquals(off, files())
    }

    private fun newBuild() = ProjectGenerator(testConfiguration(), wrapperInstaller = { _, _, _ -> }, startVersionControl = { _, _ -> })
        .create(NewProjectRequest(name = "My Game", packageName = "com.example.mygame", parentDirectory = File(parentDirectory, "other")))
        .resolve("build.gradle.kts").readText()

    private fun shownId() = assertIs<TargetChange.Proposed>(targets.change(GameTarget.ANDROID, isOn = true)).id

    private val desktopOff = SetTarget.Input(GameTarget.DESKTOP, isOn = false)
}
