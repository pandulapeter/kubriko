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

import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.rightClick
import com.pandulapeter.kubrikoCreator.recent.RecentProject
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class RecentProjectsListTest {
    private val root = createTempDirectory("recent-projects").toFile()

    /**
     * Longer than the window is wide wherever the system keeps its temporary folders, so both paths are shown cut.
     */
    private val folder = File(root, "games-made-with-kubriko-creator/platformers-with-many-levels/the-breakout-clone-from-the-first-tutorial/the-copy-that-is-played").apply { mkdirs() }
    private val present = RecentProject(path = folder.path, name = "Breakout", lastOpened = 2)
    private val missing = RecentProject(path = File(folder, "gone").path, name = "Lost Game", lastOpened = 1)
    private val calls = mutableListOf<String>()

    @AfterTest
    fun cleanUp() {
        root.deleteRecursively()
    }

    @Test
    fun aProjectOpensOnAClickAndAMissingOneAsksWhereItIs() = uiTest(width = 600, height = 300) {
        showList()
        onNode(hasText("Not found: …", substring = true) and textEndingWith("gone")).assertIsDisplayed()
        onNode(hasText("…", substring = true) and textEndingWith(folder.name)).assertIsDisplayed()
        onNodeWithText("Breakout").performClick()
        onNodeWithText("Lost Game").performClick()
        assertEquals(listOf("open Breakout", "locate Lost Game"), calls)
        saveSnapshot("recent-projects")
    }

    @Test
    fun aRightClickOffersOpeningAndRemoving() = uiTest(width = 600, height = 300) {
        showList()
        onNodeWithText("Breakout").performMouseInput { rightClick() }
        onNodeWithText("Open").assertIsDisplayed()
        saveSnapshot("recent-projects-menu")
        onNodeWithText("Remove from the list").performClick()
        assertEquals(listOf("forget Breakout"), calls)
    }

    @Test
    fun aMissingProjectsMenuOffersLocatingItInsteadOfOpening() = uiTest(width = 600, height = 300) {
        showList()
        onAllNodesWithContentDescription("More options")[1].performClick()
        onAllNodesWithText("Open").assertCountEquals(0)
        onNodeWithText("Locate…").performClick()
        assertEquals(listOf("locate Lost Game"), calls)
    }

    private fun textEndingWith(end: String) = SemanticsMatcher("its text ends with $end") { node ->
        node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { it.text.endsWith(end) }
    }

    private fun ComposeUiTest.showList() {
        showing {
            RecentProjectsList(
                projects = listOf(present, missing),
                onOpen = { calls += "open ${it.name}" },
                onLocate = { calls += "locate ${it.name}" },
                onForget = { calls += "forget ${it.name}" },
            )
        }
        waitUntil { onAllNodes(hasText("Not found", substring = true)).fetchSemanticsNodes().isNotEmpty() }
    }
}
