/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ai.assistant

import com.pandulapeter.kubrikoCreator.mcp.clients.ProcessTimeoutException
import kotlinx.coroutines.CancellationException

/**
 * Whether a conversation of the assistant panel can take prompts.
 */
public sealed interface ChatState {

    /**
     * The agent is being started, which the first time includes `npx` downloading it.
     */
    public data object Starting : ChatState

    /**
     * The agent takes prompts.
     */
    public data object Ready : ChatState

    /**
     * @param details The agent's last lines of standard error, or the error's own words.
     */
    public data class Failed(
        val reason: FailureReason,
        val details: List<String> = emptyList(),
    ) : ChatState {

        internal companion object {
            /**
             * What a conversation says when starting it, or continuing it, failed with [exception].
             */
            fun of(exception: Exception) = when (exception) {
                is NodeMissingException -> Failed(FailureReason.NODE_MISSING)
                is UvMissingException -> Failed(FailureReason.UV_MISSING)
                is ProcessTimeoutException -> Failed(FailureReason.SHELL_NOT_ANSWERING)
                is ConversationLostException -> Failed(FailureReason.CONVERSATION_LOST)
                is AgentStartException -> Failed(exception.failureReason, exception.errorOutput)
                // Not a cancellation of the conversation's own: a request the SDK gave up on.
                is CancellationException -> Failed(FailureReason.AGENT_NOT_STARTED)
                else -> when {
                    exception.isAuthRequired() -> Failed(FailureReason.AUTH_REQUIRED)
                    exception.isAgentError() -> Failed(FailureReason.PROMPT_FAILED, listOfNotNull(exception.message))
                    else -> Failed(FailureReason.AGENT_NOT_STARTED, listOfNotNull(exception.message))
                }
            }
        }
    }
}
