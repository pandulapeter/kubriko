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

import androidx.compose.runtime.Recomposer
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithText
import com.agentclientprotocol.model.ContentBlock
import com.agentclientprotocol.model.SessionUpdate
import com.pandulapeter.kubrikoCreator.ai.assistant.AssistantChat
import com.pandulapeter.kubrikoCreator.ai.assistant.SavedConversation
import com.pandulapeter.kubrikoCreator.ai.assistant.TranscriptItem
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.util.concurrent.Executors
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds

@OptIn(ExperimentalTestApi::class)
class ConversationMenuTest {
    private val mainThread = Executors.newSingleThreadExecutor().asCoroutineDispatcher()
    private val scope = CoroutineScope(SupervisorJob() + mainThread)

    @AfterTest
    fun tearDown() {
        scope.cancel()
        mainThread.close()
    }

    @Test
    fun aStreamedAnswerDoesntComposeTheMenuAgain() = uiTest {
        val updates = Channel<SessionUpdate>(Channel.UNLIMITED)
        val chat = AssistantChat(
            parentScope = scope,
            start = { _, onHistory ->
                for (update in updates) onHistory(update)
                awaitCancellation()
            },
            end = {},
        )
        showing { ConversationMenu(chats = listOf(chat), current = chat, savedConversations = emptyList(), onSelected = {}, onResume = {}) }
        updates.trySend(SessionUpdate.UserMessageChunk(ContentBlock.Text("Make the Ball faster")))
        waitUntil(timeoutMillis = 5_000) { chat.title.value != null }
        waitForIdle()
        onNodeWithText("Make the Ball faster").assertExists()
        val changesBefore = compositionChanges()
        var answer = ""
        repeat(20) { index ->
            updates.trySend(SessionUpdate.AgentMessageChunk(ContentBlock.Text("$index ")))
            answer += "$index "
            runBlocking { withTimeout(5.seconds) { chat.transcript.first { it.items.last() == TranscriptItem.AgentMessage(answer) } } }
            waitForIdle()
        }
        assertEquals(changesBefore, compositionChanges())
    }

    @Test
    fun aContinuedConversationIsNamedBeforeItsHistoryArrives() = uiTest {
        val saved = SavedConversation("/projects/breakout", "claude-acp", "earlier", "Add a player", updatedAt = 1)
        val chat = AssistantChat(parentScope = scope, start = { _, _ -> awaitCancellation() }, end = {}, continued = saved)
        showing { ConversationMenu(chats = listOf(chat), current = chat, savedConversations = emptyList(), onSelected = {}, onResume = {}) }
        onNodeWithText("Add a player").assertExists()
    }

    private fun compositionChanges() = Recomposer.runningRecomposers.value.sumOf { it.changeCount }
}
