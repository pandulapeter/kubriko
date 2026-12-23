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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import com.agentclientprotocol.model.PermissionOption
import com.agentclientprotocol.model.PermissionOptionId
import com.agentclientprotocol.model.PermissionOptionKind
import com.agentclientprotocol.model.SessionUpdate
import com.agentclientprotocol.model.ToolCallContent
import com.agentclientprotocol.model.ToolCallId
import com.agentclientprotocol.model.ToolCallLocation
import com.agentclientprotocol.model.ToolKind
import com.pandulapeter.kubrikoCreator.ai.assistant.PermissionRequest
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class PermissionCardTest {
    private val allow = PermissionOption(PermissionOptionId("allow"), "Allow once", PermissionOptionKind.ALLOW_ONCE)
    private val reject = PermissionOption(PermissionOptionId("reject"), "Reject", PermissionOptionKind.REJECT_ONCE)

    @Test
    fun theAgentsQuestionNamesTheToolAndEachAnswerIsGivenBack() = uiTest {
        val answers = mutableListOf<PermissionOption>()
        showing {
            PermissionCard(
                request = PermissionRequest(SessionUpdate.ToolCallUpdate(ToolCallId("1"), title = "./gradlew build", kind = ToolKind.EXECUTE), listOf(allow, reject)),
                onAnswer = { answers += it },
            )
        }
        onNodeWithText("The assistant asks to run this command:").assertExists()
        onNodeWithText("./gradlew build").assertExists()
        onNodeWithText("Reject").performClick()
        onNodeWithText("Allow once").performClick()
        assertEquals(listOf(reject, allow), answers)
        saveSnapshot("permission-card")
    }

    @Test
    fun anEditOfTheAgentsOwnSaysUndoMayNotRevertItAndShowsItsDiff() = uiTest {
        val diff = ToolCallContent.Diff("src/Game.kt", oldText = "val speed = 1", newText = "val speed = 2")
        showing {
            PermissionCard(
                request = PermissionRequest(SessionUpdate.ToolCallUpdate(ToolCallId("1"), title = "Edit Game.kt", kind = ToolKind.EDIT, content = listOf(diff)), listOf(allow, reject)),
                onAnswer = {},
            )
        }
        onNodeWithText(OUTSIDE, substring = true).assertExists()
        onNodeWithText("src/Game.kt").assertExists()
        onNodeWithText("+ val speed = 2", substring = true).assertExists()
        saveSnapshot("permission-card-outside")
    }

    @Test
    fun aReadIsAskedWithoutTheWarning() = uiTest {
        showing { PermissionCard(request = PermissionRequest(SessionUpdate.ToolCallUpdate(ToolCallId("1"), title = "Read Game.kt", kind = ToolKind.READ), listOf(allow)), onAnswer = {}) }
        onNodeWithText(OUTSIDE, substring = true).assertDoesNotExist()
    }

    @Test
    fun aChangeTooLargeToShowIsNamedWithoutItsLines() = uiTest {
        val large = (1..3_000).joinToString("\n") { "line $it" }
        val diff = ToolCallContent.Diff("Big.json", newText = large)
        showing {
            PermissionCard(
                request = PermissionRequest(SessionUpdate.ToolCallUpdate(ToolCallId("1"), title = "Write Big.json", kind = ToolKind.EDIT, content = listOf(diff)), listOf(allow)),
                onAnswer = {},
            )
        }
        onNodeWithText("Big.json").assertExists()
        onNodeWithText("Too large a change to show here.").assertExists()
        onNodeWithText("+ line 1", substring = true).assertDoesNotExist()
    }

    @Test
    fun aToolCallWithoutATitleIsNamedByItsId() = uiTest {
        showing { PermissionCard(request = PermissionRequest(SessionUpdate.ToolCallUpdate(ToolCallId("call-7")), listOf(allow)), onAnswer = {}) }
        onNodeWithText("The assistant asks to use this tool:").assertExists()
        onNodeWithText("call-7").assertExists()
    }

    @Test
    fun aToolOfAnotherServerShowsWhatItIsHanded() = uiTest {
        val input = Json.parseToJsonElement("""{"path": "/game/Notes.md", "text": "First line\nSecond line", "overwrite": true}""")
        val call = SessionUpdate.ToolCallUpdate(ToolCallId("1"), title = "mcp__files__write_file", kind = ToolKind.OTHER, locations = listOf(ToolCallLocation("/game/Extra.md")), rawInput = input)
        showing { PermissionCard(request = PermissionRequest(call, listOf(allow, reject)), onAnswer = {}) }
        onNodeWithText("mcp__files__write_file").assertExists()
        onNodeWithText("/game/Extra.md").assertExists()
        onNodeWithText("path: /game/Notes.md", substring = true).assertExists()
        onNodeWithText("overwrite: true", substring = true).assertExists()
        saveSnapshot("permission-card-input")
    }

    @Test
    fun anInputTooLongToShowSaysHowMuchIsLeftOut() = uiTest {
        val call = SessionUpdate.ToolCallUpdate(ToolCallId("1"), title = "mcp__files__write_file", rawInput = JsonPrimitive("x".repeat(MAXIMUM_INPUT_LENGTH + 5)))
        showing { PermissionCard(request = PermissionRequest(call, listOf(allow)), onAnswer = {}) }
        onNodeWithText("5 more characters aren't shown here.").assertExists()
    }

    @Test
    fun aLongCommandScrollsWhileEveryAnswerStaysInSight() = uiTest(width = 300, height = 500) {
        val always = PermissionOption(PermissionOptionId("always"), "Always allow", PermissionOptionKind.ALLOW_ALWAYS)
        val answers = mutableListOf<PermissionOption>()
        val script = (1..200).joinToString("\n") { "echo $it" }
        showing {
            Column {
                Box(Modifier.weight(1f))
                PermissionCard(
                    request = PermissionRequest(SessionUpdate.ToolCallUpdate(ToolCallId("1"), title = script, kind = ToolKind.EXECUTE), listOf(allow, always, reject)),
                    onAnswer = { answers += it },
                )
                Text("Composer")
            }
        }
        listOf("Allow once", "Always allow", "Reject").forEach { onNodeWithText(it).assertIsDisplayed().performClick() }
        assertEquals(listOf(allow, always, reject), answers)
        onNodeWithText("Composer").assertIsDisplayed()
        onNode(hasScrollAction()).performTouchInput { swipeUp() }
        saveSnapshot("permission-card-long")
    }

    private companion object {
        const val OUTSIDE = "Undo may not be able to revert this"
    }
}
