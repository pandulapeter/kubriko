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

package com.pandulapeter.kubrikoCreator.template

import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.testing.testAndroidVersions
import com.pandulapeter.kubrikoCreator.testing.testConfiguration
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Targets of build files with parts commented out, and turned on and off in any order.
 */
class GameTargetsInOddBuildFilesTest {
    private val parentDirectory = createTempDirectory().toFile()
    private val directory = ProjectGenerator(testConfiguration(), wrapperInstaller = { _, _, _ -> }, startVersionControl = { _, _ -> })
        .create(NewProjectRequest(name = "My Game", packageName = "com.example.mygame", parentDirectory = parentDirectory))
    private val sdk = File(parentDirectory, "sdk").apply { File(this, "platforms").mkdirs() }
    private val host = object : TargetHost {
        override val canBuildIos = true

        override fun androidSdk(rootDirectory: File) = sdk
    }
    private val targets = GameTargets(directory, testAndroidVersions, host)
    private val buildFile = File(directory, "build.gradle.kts")
    private val newBuild = buildFile.readText()

    @AfterTest
    fun tearDown() {
        parentDirectory.deleteRecursively()
    }

    @Test
    fun aTargetCommentedOutIsOffAndCanBeTurnedOn() {
        val web = "    @OptIn(ExperimentalWasmDsl::class)\n    wasmJs {\n        browser()\n        binaries.executable()\n    }\n"
        change(web, "    /*\n$web    */\n")
        assertFalse(isOn(GameTarget.WEB))
        turn(GameTarget.WEB, isOn = true)
        assertTrue(isOn(GameTarget.WEB))
    }

    @Test
    fun aCommentNamingATargetDoesntKeepItFromBeingTurnedOff() {
        change(DESKTOP, "$DESKTOP    // iosSimulatorArm64(),\n")
        val build = buildFile.readText()
        assertFalse(isOn(GameTarget.IOS))
        turn(GameTarget.IOS, isOn = true)
        assertTrue(isOn(GameTarget.IOS))
        turn(GameTarget.IOS, isOn = false)
        assertEquals(build, buildFile.readText())
    }

    @Test
    fun aTargetWhosePartsAreInACommentTurningItOnWouldTakeForItsOwnIsLeftToTheUser() {
        change("plugins {\n", "plugins {\n    /*\n    alias(libs.plugins.android.kotlinMultiplatformLibrary)\n    */\n")
        assertFalse(isOn(GameTarget.ANDROID))
        assertEquals(TargetChange.Refused(TargetProblem.CHANGED_BY_HAND, listOf("android")), targets.change(GameTarget.ANDROID, isOn = true))
    }

    @Test
    fun targetsTurnedOnAndOffInAnyOrderLeaveTheBuildFilesAsTheyWere() = listOf("\n", "\r\n").forEach { lineBreak ->
        val files = listOf("build.gradle.kts", "settings.gradle.kts", "gradle/libs.versions.toml").map { File(directory, it) }
        files.forEach { it.writeText(it.readText().replace("\r\n", "\n").replace("\n", lineBreak)) }
        val before = files.map { it.readText() }
        val random = Random(7)
        val changeable = listOf(GameTarget.WEB, GameTarget.ANDROID, GameTarget.IOS)
        repeat(20) {
            val target = changeable.random(random)
            val turnsOn = !isOn(target)
            turn(target, isOn = turnsOn)
            assertEquals(turnsOn, isOn(target))
        }
        changeable.filter { isOn(it) != (it == GameTarget.WEB) }.shuffled(random).forEach { turn(it, isOn = it == GameTarget.WEB) }
        assertEquals(before, files.map { it.readText() })
    }

    private fun change(old: String, new: String) {
        assertTrue(old in newBuild)
        buildFile.writeText(newBuild.replace(old, new))
    }

    private fun isOn(target: GameTarget) = targets.read()!!.single { it.target == target }.isOn

    private fun turn(target: GameTarget, isOn: Boolean) = assertTrue(targets.apply(assertIs<TargetChange.Proposed>(targets.change(target, isOn))))

    private companion object {
        const val DESKTOP = "    jvm(\"desktop\")\n"
    }
}
