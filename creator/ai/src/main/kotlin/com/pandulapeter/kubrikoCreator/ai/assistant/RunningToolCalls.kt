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

import com.agentclientprotocol.model.SessionUpdate
import com.agentclientprotocol.model.ToolCallId
import com.agentclientprotocol.model.ToolCallStatus
import java.util.concurrent.ConcurrentHashMap

/**
 * What an agent said about each of its running tool calls, for the questions it asks about them, which may leave out
 * what it said before.
 */
internal class RunningToolCalls {
    private val calls = ConcurrentHashMap<ToolCallId, SessionUpdate.ToolCallUpdate>()

    /**
     * Notes what [update] says of a tool call, returning all that is known of the call, or null if it is about none. An
     * update that doesn't say how a call goes doesn't make it run ([ids]): it may have ended before.
     */
    fun follow(update: SessionUpdate): SessionUpdate.ToolCallUpdate? {
        val call = when (update) {
            is SessionUpdate.ToolCall -> SessionUpdate.ToolCallUpdate(
                toolCallId = update.toolCallId,
                title = update.title,
                kind = update.kind,
                status = update.status,
                content = update.content,
                locations = update.locations,
                rawInput = update.rawInput,
            )
            is SessionUpdate.ToolCallUpdate -> complete(update)
            else -> return null
        }
        when {
            call.hasEnded -> calls.remove(call.toolCallId)
            update is SessionUpdate.ToolCall || call.status != null || calls.containsKey(call.toolCallId) -> calls[call.toolCallId] = call
        }
        return call
    }

    /**
     * The calls that run now.
     */
    val ids: Set<ToolCallId> get() = calls.keys.toSet()

    /**
     * Forgets every call but [ids], those that ran before the turn that is over: one that was stopped is never said to have
     * ended.
     */
    fun forgetAllBut(ids: Set<ToolCallId>) {
        calls.keys.retainAll(ids)
    }

    /**
     * [toolCall] with what it leaves out as the agent gave it before.
     */
    fun complete(toolCall: SessionUpdate.ToolCallUpdate): SessionUpdate.ToolCallUpdate {
        val known = calls[toolCall.toolCallId] ?: return toolCall
        return toolCall.copy(
            title = toolCall.title ?: known.title,
            kind = toolCall.kind ?: known.kind,
            content = toolCall.content ?: known.content,
            locations = toolCall.locations ?: known.locations,
            rawInput = toolCall.rawInput ?: known.rawInput,
        )
    }
}

internal val SessionUpdate.ToolCallUpdate.hasEnded: Boolean
    get() = status == ToolCallStatus.COMPLETED || status == ToolCallStatus.FAILED
