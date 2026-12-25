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

import kotlinx.serialization.json.JsonElement

/**
 * What Kubriko Creator does for an agent beyond the fallbacks it chooses from the agent's `initialize` answer. Only an
 * agent checked in a real session gets a profile; every other one runs on [fallback].
 *
 * @param sessionMeta The `_meta` a conversation starts with, given the system prompt, or null for an agent that gets the
 *   system prompt as it advertises taking it ([AntigravityMeta]), or else as its first prompt's leading text.
 * @param alwaysUsesHttpTools Whether the agent reaches Kubriko Creator's tools over HTTP even without advertising it.
 * @param usesAnthropicApiKey Whether the agent can sign in with the user's Anthropic API key ([ClaudeApiKey]).
 * @param readsClaudeFiles Whether the agent reads the `CLAUDE.md` of every folder it works in by itself. It is told where
 *   the other rules of folders are ([com.pandulapeter.kubrikoCreator.context.FolderRules]), and which it missed once it changed a file.
 * @param environment Variables the agent is started with, under any the user's own configuration sets.
 */
public data class AgentProfile(
    val sessionMeta: ((systemPrompt: String) -> JsonElement)?,
    val alwaysUsesHttpTools: Boolean,
    val usesAnthropicApiKey: Boolean,
    val readsClaudeFiles: Boolean = false,
    val environment: Map<String, String> = emptyMap(),
) {
    internal companion object {
        internal val claude = AgentProfile(
            sessionMeta = ClaudeAgentOptions::sessionMeta,
            alwaysUsesHttpTools = true,
            usesAnthropicApiKey = true,
            readsClaudeFiles = true,
            // Claude Code gives up on a tool call after a minute, and ask_user waits for as long as the user takes.
            // What a task left in the background changes once its turn is over would be in no turn's Undo.
            environment = mapOf(
                "MCP_TOOL_TIMEOUT" to TOOL_CALL_TIMEOUT_IN_MILLISECONDS.toString(),
                "CLAUDE_CODE_DISABLE_BACKGROUND_TASKS" to "1",
            ),
        )
        internal val fallback = AgentProfile(
            sessionMeta = null,
            alwaysUsesHttpTools = false,
            usesAnthropicApiKey = false,
        )

        /**
         * How long Claude Agent waits for one of Kubriko Creator's tools: a day, as long as nobody could mean to leave a
         * question unanswered and come back to it.
         */
        internal const val TOOL_CALL_TIMEOUT_IN_MILLISECONDS = 24L * 60 * 60 * 1000
    }
}
