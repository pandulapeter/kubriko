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
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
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
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object SetCustomEventDetails : WriteCommand<SetCustomEventDetails.Input> {
    private const val OTHER = "other"

    override val name: String = "set_custom_event_details"
    override val description: String = "Changes what a custom Event says about itself (its description) or whether it tells who sent it; what is left out stays as it is."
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
                .firstOrNull { type -> type.events.any { event -> event.receives(input.customEvent) && event.usesSender(actorTypeNames) } }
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
    private fun EventDefinition.usesSender(actorTypeNames: Set<String>) = outsideWithActors(blocks).let { reachingSender ->
        reachingSender.any { it.reachesOther(actorTypeNames) } || isOwnValueCheckedOrNamedInKotlin(copy(blocks = reachingSender), OTHER)
    }

    @Serializable
    public data class Input(
        @Description("The custom Event's name.")
        @SerialName("customEvent") val customEvent: String,
        @Description("What it means, in one short line; empty to say nothing.")
        @SerialName("description") val description: String? = null,
        @Description("Whether it tells who sent it, reached as other by the Events receiving it. Only Actor types can send one that does.")
        @SerialName("hasSender") val hasSender: Boolean? = null,
    )
}
