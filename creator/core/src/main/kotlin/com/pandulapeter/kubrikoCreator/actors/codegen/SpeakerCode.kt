/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.GeneratedNames
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.REMOVED_FIELD

/**
 * What the class of an Actor type with Events about the conversations its Actors are in has for them: [INTERFACE], declared
 * beside the class holding the conversations ([ConversationsCode.PLAYER]), which tells its Actors.
 */
internal object SpeakerCode {
    const val INTERFACE = GeneratedNames.SPEAKER

    /**
     * The function of the Events of [type].
     */
    fun functionOf(type: EventType) = (if (type == EventType.CONVERSATION_STARTED) "onConversationStarted()" else "onConversationEnded()").let { EventFunctions.Function(it, it) }

    /**
     * The members running [events], whose functions [callOf] calls, with [overrides] for the interface's members.
     */
    fun StringBuilder.appendSpeakerMembers(events: List<EventDefinition>, callOf: (List<EventDefinition>) -> String?, overrides: String) {
        listOf("_onConversationStarted" to EventType.CONVERSATION_STARTED, "_onConversationEnded" to EventType.CONVERSATION_ENDED).forEach { (member, type) ->
            val call = callOf(events.filter { it.type == type }) ?: return@forEach
            appendLine()
            appendLine("    ${overrides}fun $member() {")
            appendLine("        if (!$REMOVED_FIELD) $call")
            appendLine("    }")
        }
    }
}
