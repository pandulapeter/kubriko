/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.customEvents

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.givesOther
import com.pandulapeter.kubrikoCreator.actors.isOwnValueCheckedOrNamedInKotlin
import com.pandulapeter.kubrikoCreator.actors.outsideWithActors
import com.pandulapeter.kubrikoCreator.actors.reachesOther
import com.pandulapeter.kubrikoCreator.actors.receives
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.actorTypes.scopeOf
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object SetCustomEventDetails : WriteCommand<SetCustomEventDetails.Input> {
    private const val OTHER = "other"

    override val name: String = "set_custom_event_details"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.CustomEvent(input.customEvent)

    override fun mergeKey(input: Input): String = "$name:${input.customEvent}:${input.description != null}:${input.hasSender != null}"

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateCustomEvent(input.customEvent) ?: when (input.hasSender) {
        // A Manager type has no Actor to send as, and a receiver sending back to the sender needs one.
        true -> context.requireBlockTypes.types.value.filterIsInstance<ManagerTypeDefinition>()
            .firstOrNull { type -> type.events.any { event -> event.blocks.any { it is BlockDefinition.SendEvent && it.event == input.customEvent } } }
            ?.let { Rejection(CommandProblem.CUSTOM_EVENT_SENT_BY_MANAGER, it.name, input.customEvent) }
        false -> {
            val actorTypeNames = context.requireBlockTypes.actorTypes.value.mapTo(HashSet()) { it.name }
            context.receiversOf(input.customEvent)
                .firstOrNull { type -> type.events.any { event -> event.receives(input.customEvent) && event.usesSender(actorTypeNames, context.scopeOf(type).forEvent(event)) } }
                ?.let { Rejection(CommandProblem.CUSTOM_EVENT_SENDER_USED, it.name, input.customEvent) }
        }
        null -> null
    }

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.requireCustomEvent(input.customEvent).let { event ->
        context.changeCustomEvent(
            event.copy(
                description = if (input.description == null) event.description else input.description.ifBlank { null },
                hasSender = input.hasSender ?: event.hasSender,
            ),
        )
    }

    /**
     * Whether these Blocks reach the Actor that sent what the Event receives, with a Block or in Kotlin naming `other`.
     */
    private fun EventDefinition.usesSender(actorTypeNames: Set<String>, scope: BlockScope) = outsideWithActors(blocks).let { reachingSender ->
        reachingSender.any { it.reachesOther(actorTypeNames) || scope.givesOther(it) } || isOwnValueCheckedOrNamedInKotlin(copy(blocks = reachingSender), OTHER)
    }

    @Serializable
    public data class Input(
        @SerialName("customEvent") val customEvent: String,
        @SerialName("description") val description: String? = null,
        @SerialName("hasSender") val hasSender: Boolean? = null,
    )
}
