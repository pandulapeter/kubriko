/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.assistant

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.agentclientprotocol.model.ToolCallId
import com.agentclientprotocol.model.ToolCallStatus
import com.pandulapeter.kubrikoCreator.ai.assistant.TranscriptItem
import com.pandulapeter.kubrikoCreator.commands.AiStepOrigin
import com.pandulapeter.kubrikoCreator.commands.RunApprovals
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class RunApprovalCardTest {
    private val request = RunApprovals.RunRequest(id = 7, origin = AiStepOrigin("conversation"), changedCount = 3)

    @Test
    fun aRunRequestIsAllowedOrDeclinedInTheConversationInsteadOfWorking() = uiTest {
        val answers = mutableListOf<Pair<Long, Boolean>>()
        showing {
            AssistantTranscriptList(
                items = listOf(TranscriptItem.UserMessage("Play it."), TranscriptItem.ToolCall(ToolCallId("toolu_1"), "mcp__kubriko-creator__start_game", status = ToolCallStatus.IN_PROGRESS)),
                isBusy = true,
                steps = emptyMap(),
                onShowStep = {},
                runRequests = RunRequests(listOf(request)) { id, isAllowed -> answers += id to isAllowed },
            )
        }
        saveSnapshot("run-approval-card")
        onNodeWithText("3 files changed").assertExists()
        onNodeWithText("Working", substring = true).assertDoesNotExist()
        onNodeWithText("Don't run").performClick()
        onNodeWithText("Run").performClick()
        assertEquals(listOf(7L to false, 7L to true), answers)
    }

    @Test
    fun aRunAskedAboutAgainNamesWhatChangedMeanwhile() = uiTest {
        val paths = (1..7).map { "src/commonMain/kotlin/com/example/breakout/levels/Level$it.kt" }
        showing { RunApprovalCard(request = request.copy(changedCount = 9, changedMeanwhile = paths), onAnswer = {}) }
        onNodeWithText("More changed", substring = true).assertExists()
        onNodeWithText("Level5.kt", substring = true).assertExists()
        onNodeWithText("Level6.kt", substring = true).assertDoesNotExist()
        onNodeWithText("and 2 more files").assertExists()
        onNodeWithText("9 files changed").assertExists()
        saveSnapshot("run-approval-card-again")
    }

    @Test
    fun aBuildIsAskedAboutAsOne() = uiTest {
        val answers = mutableListOf<Boolean>()
        showing { RunApprovalCard(request = request.copy(changedCount = 1, isBuildOnly = true), onAnswer = { answers += it }) }
        onNodeWithText("The assistant wants to build the project", substring = true).assertExists()
        onNodeWithText("1 file changed").assertExists()
        onNodeWithText("Don't build").performClick()
        onNodeWithText("Build").performClick()
        assertEquals(listOf(false, true), answers)
        saveSnapshot("run-approval-card-build")
    }

    @Test
    fun filesUndoDoesNotReachAreNamed() = uiTest {
        showing { RunApprovalCard(request = request.copy(changedCount = 2, uncovered = listOf("node_modules/skiko/skiko.js")), onAnswer = {}) }
        onNodeWithText("Undo doesn't reach these files", substring = true).assertExists()
        onNodeWithText("skiko.js", substring = true).assertExists()
        saveSnapshot("run-approval-card-uncovered")
    }

    @Test
    fun aTaskThatWentSilentIsSaidToMakeTheUsersOwnChangesCount() = uiTest {
        showing { RunApprovalCard(request = request.copy(isAnyTaskSilent = true), onAnswer = {}) }
        onNodeWithText("never said it ended", substring = true).assertExists()
        saveSnapshot("run-approval-card-silent-task")
    }

    @Test
    fun filesThatCouldNotBeReadAreNamed() = uiTest {
        showing { RunApprovalCard(request = request.copy(changedCount = 0, unread = listOf("src/commonMain/composeResources/locked")), onAnswer = {}) }
        onNodeWithText("couldn't read these", substring = true).assertExists()
        onNodeWithText("locked", substring = true).assertExists()
        onNodeWithText("0 files changed").assertDoesNotExist()
        saveSnapshot("run-approval-card-unread")
    }

    @Test
    fun aRequestWhoseChangesCantBeCountedSaysNoCount() = uiTest {
        showing { RunApprovalCard(request = request.copy(changedCount = null), onAnswer = {}) }
        onNodeWithText("changed", substring = true).assertExists()
        onNodeWithText("files changed", substring = true).assertDoesNotExist()
    }
}
