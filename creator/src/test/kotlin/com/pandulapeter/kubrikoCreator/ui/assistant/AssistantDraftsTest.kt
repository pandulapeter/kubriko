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

import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.pandulapeter.kubrikoCreator.ai.assistant.AssistantChat
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancel
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class AssistantDraftsTest {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
    private val drafts = AssistantDrafts()

    @AfterTest
    fun tearDown() = scope.cancel()

    private fun chat() = AssistantChat(parentScope = scope, start = { _, _ -> awaitCancellation() }, end = {})

    @Test
    fun eachConversationKeepsItsOwnText() {
        val first = chat()
        val second = chat()
        drafts.of(first).setTextAndPlaceCursorAtEnd("Make the Ball faster")
        assertEquals("", drafts.of(second).text.toString())
        assertEquals("Make the Ball faster", drafts.of(first).text.toString())
    }
}
