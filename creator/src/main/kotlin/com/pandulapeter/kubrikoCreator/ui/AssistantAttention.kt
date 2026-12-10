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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import com.pandulapeter.kubrikoCreator.ai.assistant.AssistantChat
import com.pandulapeter.kubrikoCreator.commands.UserQuestions
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf

/**
 * What the AI panel's toggle says about the assistant while the panel may be closed.
 */
internal enum class AssistantAttention {
    NONE,
    WORKING,
    NEEDS_ANSWER,
}

/**
 * A question or a permission request waits for the user even while a turn runs, so it wins over working.
 */
internal fun assistantAttentionOf(
    isWorking: Boolean,
    hasPermissionRequest: Boolean,
    hasQuestion: Boolean,
) = when {
    hasPermissionRequest || hasQuestion -> AssistantAttention.NEEDS_ANSWER
    isWorking -> AssistantAttention.WORKING
    else -> AssistantAttention.NONE
}

/**
 * What the assistant asks of the user's attention: whether a turn runs ([isWorking]), and whether one of the [chats]
 * waits for a permission or an AI (an outside client's too) for an answer to one of its [questions]. Always
 * [AssistantAttention.NONE] while AI features are off.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Composable
internal fun rememberAssistantAttention(
    isWorking: StateFlow<Boolean>,
    chats: StateFlow<List<AssistantChat>>,
    questions: UserQuestions,
): AssistantAttention {
    val attention = remember(isWorking, chats, questions) {
        val hasPermissionRequest = chats.flatMapLatest { open ->
            if (open.isEmpty()) flowOf(false) else combine(open.map(AssistantChat::permissionRequest)) { requests -> requests.any { it != null } }
        }
        combine(isWorking, hasPermissionRequest, questions.pending) { working, permission, pending -> assistantAttentionOf(working, permission, pending.isNotEmpty()) }
    }
    val value = attention.collectAsState(AssistantAttention.NONE).value
    return if (LocalIsAiEnabled.current) value else AssistantAttention.NONE
}
