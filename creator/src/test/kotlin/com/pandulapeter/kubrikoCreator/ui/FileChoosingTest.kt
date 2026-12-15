/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.actors.ResourceKind
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import com.pandulapeter.kubrikoCreator.testing.uiTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class FileChoosingTest {

    private class FakeFileChoosing(
        var folder: File? = null,
        var files: List<File> = emptyList(),
    ) : FileChoosing {
        val askedExtensions = mutableListOf<Set<String>>()

        override fun folder(title: String, initialDirectory: File?) = folder

        override fun files(title: String, extensions: Set<String>, isMultiple: Boolean): List<File> {
            askedExtensions += extensions
            return files
        }
    }

    @Test
    fun openOnTheWelcomeScreenOpensTheFolderChosenAndNothingWhenNoneIs() = uiTest(width = 900, height = 600) {
        val fileChoosing = FakeFileChoosing()
        val opened = mutableListOf<File>()
        showing {
            CompositionLocalProvider(LocalFileChoosing provides fileChoosing) {
                WelcomeScreen(
                    error = null,
                    errorArguments = emptyList(),
                    recentProjects = emptyList(),
                    onNewProject = {},
                    onOpenProject = { opened += it },
                    onForgetRecentProject = {},
                    onOpenSettings = {},
                )
            }
        }
        onNodeWithText("Open project…").performClick()
        waitForIdle()
        assertEquals(emptyList(), opened)
        fileChoosing.folder = File("games/breakout")
        onNodeWithText("Open project…").performClick()
        waitForIdle()
        assertEquals(listOf(File("games/breakout")), opened)
    }

    @Test
    fun addingASpriteTakesOnlyTheFilesThatAreSprites() {
        val folder = testDirectory()
        val fileChoosing = FakeFileChoosing(files = listOf("ball.PNG", "hit.wav", "notes.txt").map { File(folder, it).apply { writeText("x") } } + File(folder, "gone.png"))
        assertEquals(listOf("ball.PNG"), fileChoosing.resourceFiles(ResourceKind.SPRITE, "Add sprite").map { it.name })
        assertEquals(listOf(setOf("png", "jpg", "jpeg", "webp")), fileChoosing.askedExtensions)
    }

    @Test
    fun framesComeInTheOrderOfTheirNumbers() {
        val folder = testDirectory()
        val fileChoosing = FakeFileChoosing(files = listOf("walk-10.png", "walk-2.png", "walk-1.png", "walk.wav").map { File(folder, it).apply { writeText("x") } })
        assertEquals(listOf("walk-1.png", "walk-2.png", "walk-10.png"), fileChoosing.frameFiles("Choose").map { it.name })
    }
}
