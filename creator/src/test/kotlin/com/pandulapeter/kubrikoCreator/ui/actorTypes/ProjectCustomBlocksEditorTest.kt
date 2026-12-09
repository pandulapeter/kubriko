/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddEvent
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ProjectCustomBlocksEditorTest {
    private val standIn = ProjectCustomBlocks.standIn(listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "spin", blocks = listOf(BlockDefinition.Log("Spinning")))))

    @Test
    fun theProjectsCustomBlocksShowNoTypeDetailsAndOnlyCustomBlocksCanBeAdded() = uiTest(width = 1200, height = 700) {
        val dispatched = mutableListOf<Invocation<*>>()
        showing {
            BlockTypeEditor(
                definition = standIn,
                scope = BlockScope.of(standIn, emptyList()),
                sprites = SpriteChoices(),
                inheritance = Inheritance(),
                isChangedByHand = false,
                onCommand = { invocation, _ -> dispatched += invocation },
                currentDefinition = { standIn },
                onCommandIfValid = { null },
                onTypeSelected = {},
            )
        }
        onNodeWithText("Spinning").assertExists()
        assertEquals(2, onAllNodesWithText("spin").fetchSemanticsNodes().size)
        onNodeWithText("spin()").assertDoesNotExist()
        assertEquals(0, onAllNodesWithText("Properties").fetchSemanticsNodes().size)
        assertEquals(0, onAllNodesWithText("Events").fetchSemanticsNodes().size)
        saveSnapshot("project-custom-blocks")
        onNodeWithContentDescription("New shared custom Block").performClick()
        waitForIdle()
        assertEquals(0, onAllNodesWithText("Every frame").fetchSemanticsNodes().size)
        assertEquals(listOf<Any>(AddEvent), dispatched.map { it.command })
    }
}
