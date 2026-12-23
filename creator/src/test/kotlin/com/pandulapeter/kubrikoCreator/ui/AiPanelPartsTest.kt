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

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.agentclientprotocol.model.ToolCallId
import com.agentclientprotocol.model.ToolCallStatus
import com.pandulapeter.kubrikoCreator.ai.assistant.TranscriptItem
import com.pandulapeter.kubrikoCreator.commands.AiStep
import com.pandulapeter.kubrikoCreator.commands.AiStepOrigin
import com.pandulapeter.kubrikoCreator.commands.ChangeRecord
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.assistant.AssistantHeaderActions
import com.pandulapeter.kubrikoCreator.ui.assistant.AssistantTranscriptList
import com.pandulapeter.kubrikoCreator.ui.assistant.FakeAssistantPanelModel
import com.pandulapeter.kubrikoCreator.ui.assistant.rememberAssistantForms
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The AI panel's header and a conversation's transcript, rendered offscreen as the app shows them.
 */
@OptIn(ExperimentalTestApi::class)
class AiPanelPartsTest {

    @Test
    fun theHeaderNamesWhoAnswersAndKeepsTheUsersOwnToolAndTheMapInItsMenu() = uiTest {
        val selected = mutableListOf<AiPanelView>()
        var openedMaps = 0
        showing {
            val forms = rememberAssistantForms()
            AiPanelHeader(
                view = AiPanelView.ASSISTANT,
                onViewSelected = { selected += it },
                onGameMapSelected = { openedMaps++ },
                assistantActions = { AssistantHeaderActions(model = FakeAssistantPanelModel(), forms = forms) },
            )
        }
        onNodeWithText("Claude Agent").assertExists()
        onNodeWithText("Your own AI tool").assertDoesNotExist()
        saveSnapshot("ai-panel-header")
        onNodeWithText("Game map").assertDoesNotExist()
        onNodeWithContentDescription("More AI options").performClick()
        saveSnapshot("ai-panel-menu")
        onNodeWithText("Use your own AI tool instead").performClick()
        onNodeWithContentDescription("More AI options").performClick()
        onNodeWithText("Game map").performClick()
        assertEquals(listOf(AiPanelView.OWN_TOOL), selected)
        assertEquals(1, openedMaps)
    }

    @Test
    fun theUsersOwnToolLeadsBackToTheAssistant() = uiTest {
        val selected = mutableListOf<AiPanelView>()
        showing { AiPanelHeader(view = AiPanelView.OWN_TOOL, onViewSelected = { selected += it }, onGameMapSelected = {}) }
        onNodeWithText("Your own AI tool").assertExists()
        onNodeWithContentDescription("Back to the Assistant").performClick()
        assertEquals(listOf(AiPanelView.ASSISTANT), selected)
        saveSnapshot("ai-panel-header-own-tool")
    }

    @Test
    fun aTranscriptShowsMessagesCreatorsToolCallsAndWhatATurnChanged() = uiTest {
        val kept = mutableListOf<Int>()
        showing {
            AssistantTranscriptList(
                items = listOf(
                    TranscriptItem.UserMessage("Make the Ball faster"),
                    TranscriptItem.ToolCall(ToolCallId("1"), "kubriko-creator_edit_block", status = ToolCallStatus.COMPLETED),
                    TranscriptItem.TurnChanges(4, listOf(ChangeRecord(5, "edit_block", CommandTarget.BlockType("Ball", 0, 0)))),
                    TranscriptItem.AgentMessage("Done: the Ball now starts at **360**."),
                    TranscriptItem.TurnReview(4),
                ),
                isBusy = false,
                steps = emptyMap(),
                onShowStep = {},
                isTurnReviewShown = true,
                onKeepChanges = { kept += it },
            )
        }
        onNodeWithText("Make the Ball faster").assertExists()
        assertEquals(2, onAllNodesWithText("Edit Block", substring = true).fetchSemanticsNodes().size)
        onNodeWithText("kubriko-creator_edit_block").assertDoesNotExist()
        onNodeWithText("Done: the Ball now starts at 360.").assertExists()
        onNodeWithText("Undo").assertExists()
        onNodeWithText("Undo these changes").assertDoesNotExist()
        onNodeWithText("Keep").performClick()
        assertEquals(listOf(4), kept)
        saveSnapshot("transcript")
    }

    @Test
    fun withoutKeepAndUndoATurnIsUndoneFromTheCardOfItsChanges() = uiTest {
        val undone = mutableListOf<Int>()
        showing {
            AssistantTranscriptList(
                items = listOf(
                    TranscriptItem.UserMessage("Make the Ball faster"),
                    TranscriptItem.TurnChanges(4, listOf(ChangeRecord(5, "edit_block", CommandTarget.BlockType("Ball", 0, 0)))),
                    TranscriptItem.AgentMessage("Done."),
                    TranscriptItem.TurnReview(4),
                ),
                isBusy = false,
                steps = emptyMap(),
                onShowStep = {},
                onUndoChanges = { undone += it },
            )
        }
        onNodeWithText("What changed").assertExists()
        onNodeWithText("Keep").assertDoesNotExist()
        onNodeWithText("Undo").assertDoesNotExist()
        onNodeWithText("Undo these changes").performClick()
        assertEquals(listOf(4), undone)
    }

    @Test
    fun aToolCallNamesWhatItsStepWorkedOnAndGoesThereWhenClicked() = uiTest {
        val step = AiStep(id = 7, toolName = "add_block", target = CommandTarget.BlockType("Ball", 1, null), isRunning = false, origin = AiStepOrigin("c", "1"))
        val shown = mutableListOf<AiStep>()
        showing {
            AssistantTranscriptList(
                items = listOf(TranscriptItem.ToolCall(ToolCallId("1"), "kubriko-creator_add_block", status = ToolCallStatus.COMPLETED)),
                isBusy = false,
                steps = mapOf(ToolCallId("1") to step),
                onShowStep = { shown += it },
            )
        }
        onNodeWithText("Ball, Event 2", substring = true).performClick()
        assertEquals(listOf(step), shown)
        onNodeWithText("Ball, Event 2", substring = true).performClick()
        assertEquals(listOf(step, step), shown)
        saveSnapshot("transcript-tool-call-target")
    }
}
