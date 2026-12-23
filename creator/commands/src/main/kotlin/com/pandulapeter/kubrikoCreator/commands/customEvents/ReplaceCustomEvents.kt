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

import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.NotATool
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.actorTypes.requireBlockTypes
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer

/**
 * Puts custom Events as [Input.put] has them and deletes those [Input.delete] names, as one step: what the custom Event
 * commands change, and what undoes that. Kubriko Creator's own building block; not a tool.
 */
@OptIn(EditorMutation::class)
internal object ReplaceCustomEvents : WriteCommand<ReplaceCustomEvents.Input> {
    override val name = "replace_custom_events"
    override val description = ""
    override val inputSerializer: KSerializer<Input> = NotATool("ReplaceCustomEvents")

    override fun target(context: CommandContext, input: Input) = input.names.firstOrNull()?.let(CommandTarget::CustomEvent)

    override fun targets(context: CommandContext, input: Input) = input.names.mapTo(LinkedHashSet(), CommandTarget::CustomEvent)

    override fun validate(context: CommandContext, input: Input) = Rejection(CommandProblem.NO_ACTOR_TYPES).takeIf { context.blockTypes == null }

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val blockTypes = context.requireBlockTypes
        val previous = input.names.mapNotNull(blockTypes::customEvent)
        blockTypes.replaceCustomEvents(put = input.put, delete = input.delete)
        val previousNames = previous.map { it.name }
        return Applied(inverse = Invocation(ReplaceCustomEvents, Input(put = previous, delete = input.put.map { it.name }.filter { it !in previousNames })))
    }

    data class Input(
        val put: List<CustomEventDefinition> = emptyList(),
        val delete: List<String> = emptyList(),
    ) {
        val names: List<String> get() = put.map { it.name } + delete
    }
}
