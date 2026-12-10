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
import com.pandulapeter.kubrikoCreator.ai.assistant.AssistantChat
import com.pandulapeter.kubrikoCreator.commands.UserQuestions
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class AssistantAttentionTest {

    @Test
    fun nothingAskedAndNothingRunningIsNone() {
        assertEquals(AssistantAttention.NONE, assistantAttentionOf(isWorking = false, hasPermissionRequest = false, hasQuestion = false))
    }

    @Test
    fun aRunningTurnIsWorking() {
        assertEquals(AssistantAttention.WORKING, assistantAttentionOf(isWorking = true, hasPermissionRequest = false, hasQuestion = false))
    }

    @Test
    fun aPermissionRequestOrAQuestionNeedsAnAnswer() {
        assertEquals(AssistantAttention.NEEDS_ANSWER, assistantAttentionOf(isWorking = false, hasPermissionRequest = true, hasQuestion = false))
        assertEquals(AssistantAttention.NEEDS_ANSWER, assistantAttentionOf(isWorking = false, hasPermissionRequest = false, hasQuestion = true))
    }

    @Test
    fun aQuestionWinsOverWorking() {
        assertEquals(AssistantAttention.NEEDS_ANSWER, assistantAttentionOf(isWorking = true, hasPermissionRequest = false, hasQuestion = true))
        assertEquals(AssistantAttention.NEEDS_ANSWER, assistantAttentionOf(isWorking = true, hasPermissionRequest = true, hasQuestion = false))
    }

    @Test
    fun aQuestionOfAnOutsideClientIsFollowedUntilItIsAnswered() = uiTest(width = 200, height = 100) {
        val questions = UserQuestions()
        val isWorking = MutableStateFlow(true)
        var attention = AssistantAttention.NONE
        showing { attention = rememberAssistantAttention(isWorking, MutableStateFlow(emptyList<AssistantChat>()), questions) }
        waitForIdle()
        assertEquals(AssistantAttention.WORKING, attention)
        val asking = CoroutineScope(Dispatchers.Default)
        asking.launch { questions.ask("Which color?", listOf("Red", "Blue")) }
        waitUntil(timeoutMillis = 5_000) { attention == AssistantAttention.NEEDS_ANSWER }
        questions.answer(questions.pending.value.single().id, "Red")
        waitUntil(timeoutMillis = 5_000) { attention == AssistantAttention.WORKING }
        asking.cancel()
    }

    @Test
    fun nothingIsAskedOfTheUserWithAiFeaturesOff() = uiTest(width = 200, height = 100) {
        var attention = AssistantAttention.NONE
        showing {
            CompositionLocalProvider(LocalIsAiEnabled provides false) {
                attention = rememberAssistantAttention(MutableStateFlow(true), MutableStateFlow(emptyList<AssistantChat>()), UserQuestions())
            }
        }
        waitForIdle()
        assertEquals(AssistantAttention.NONE, attention)
    }
}
