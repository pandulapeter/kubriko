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

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.context.BreakoutFixture
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.workspace.workspaceController
import kotlinx.coroutines.Dispatchers
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * What the user is doing goes on, and every control stays within reach, whatever happens to the window meanwhile.
 */
@OptIn(ExperimentalTestApi::class)
class OddWindowsTest {
    private val repository = FakeBlockTypeRepository(BreakoutFixture.types)
    private val roomy = OddWindow(1600, 1000)

    private fun showingWorkspace(type: String, window: OddWindow, block: ComposeUiTest.() -> Unit) = uiTest(1600, 1000) {
        val directory = testDirectory()
        showingWorkspace(
            directory = directory,
            createController = { scope ->
                workspaceController(
                    project = CreatorProject(rootDirectory = directory, name = "Breakout"),
                    parentScope = scope,
                    ioDispatcher = Dispatchers.IO,
                    blockTypeRepository = repository,
                    openGitRepository = { null },
                    startWatching = { _, _ -> AutoCloseable {} },
                )
            },
        ) {
            awaitText(type)
            onNode(hasText(type) and isSelectable()).performClick()
            awaitText("Every frame")
            resize(window)
            waitForIdle()
            block()
        }
    }

    private fun ComposeUiTest.showDetails() {
        val tab = onAllNodes(hasText("Details") and isSelectable())
        if (tab.fetchSemanticsNodes().isNotEmpty()) tab.onFirst().performClick()
        waitForIdle()
    }

    private fun kotlinTypedStaysWhen(from: OddWindow, to: OddWindow) = showingWorkspace("Game", from) {
        showDetails()
        bringIntoView(hasContentDescription("Edit the Kotlin UI"))
        onNodeWithContentDescription("Edit the Kotlin UI").performClick()
        waitForIdle()
        onNode(hasSetTextAction() and isFocused()).performTextInput(TYPED)
        waitForIdle()
        saveSnapshot("odd-window-kotlin-typed")
        resize(to)
        waitForIdle()
        saveSnapshot("odd-window-kotlin-resized")
        val saved = (repository.stored.getValue("Game") as ManagerTypeDefinition).kotlinUi
        assertEquals(1, onAllNodes(hasSetTextAction() and hasText(TYPED, substring = true)).fetchSemanticsNodes().size, "What was typed is no longer shown (saved: $saved).")
    }

    @Test
    fun kotlinBeingTypedStaysWhenTheWindowGrowsPastWhereTheDetailsUnfold() = kotlinTypedStaysWhen(from = OddWindow(960, 600), to = roomy)

    @Test
    fun kotlinBeingTypedStaysWhenTheWindowShrinksToWhereTheDetailsFold() = kotlinTypedStaysWhen(from = roomy, to = OddWindow(960, 600))

    @Test
    fun kotlinBeingTypedStaysWhenTheWindowIsResizedWithoutFolding() = kotlinTypedStaysWhen(from = roomy, to = OddWindow(1500, 700))

    @Test
    fun theEventsShowWhenTheColumnsFoldWhileTheBlocksAreWorkedIn() = showingWorkspace("Ball", roomy) {
        onNode(hasSetTextAction() and hasText("speed")).performClick()
        onAllNodesWithContentDescription("Drag to move").onLast().performClick()
        resize(OddWindow(960, 600))
        waitForIdle()
        onNode(hasText("Events") and isSelectable()).assertIsSelected()
    }

    @Test
    fun aColorBeingPickedStaysOpenWhenTheDetailsFold() = showingWorkspace("Ball", roomy) {
        onAllNodes(hasContentDescription("Choose a color") and hasClickAction()).onFirst().performClick()
        waitForIdle()
        onNode(hasSetTextAction() and hasAnyAncestor(isDialog())).performTextReplacement("#123456")
        waitForIdle()
        assertEquals(1, onAllNodesWithText("#123456").fetchSemanticsNodes().size, "typed")
        resize(OddWindow(960, 600))
        waitForIdle()
        assertEquals(1, onAllNodesWithText("#123456").fetchSemanticsNodes().size, "resized")
    }

    @Test
    fun aPropertysNameBeingTypedIsKeptWhenTheDetailsFold() = showingWorkspace("Ball", roomy) {
        onNode(hasSetTextAction() and hasText("speed")).performTextReplacement("pace")
        resize(OddWindow(960, 600))
        waitForIdle()
        waitUntil(timeoutMillis = 5_000) { "pace" in repository.stored.getValue("Ball").properties.map { it.name } }
    }

    private companion object {
        const val TYPED = "Text(typedByTheUser)"
        var snapshots = 0
    }
}
