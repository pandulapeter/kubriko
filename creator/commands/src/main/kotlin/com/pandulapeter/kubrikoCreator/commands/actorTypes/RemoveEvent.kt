/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.routineName
import com.pandulapeter.kubrikoCreator.actors.withEventRemoved
import com.pandulapeter.kubrikoCreator.actors.withRoutineUnchosen
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.ReplaceTypes
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object RemoveEvent : WriteCommand<RemoveEvent.Input> {
    override val name: String = "remove_event"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType, eventIndex = input.eventIndex)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateEvent(input.actorType, input.eventIndex)

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val definition = context.requireType(input.actorType)
        val routine = definition.events[input.eventIndex].trigger.routine
        context.requireBlockTypes.put(definition.withEventRemoved(input.eventIndex))
        val changed = listOf(definition) + if (routine != null && routine !in context.routineNamesOf(input.actorType)) unchooseRoutine(context, input.actorType, routine) else emptyList()
        // The types as they were put the Event back whole, with everything AddEvent can't set.
        return Applied(inverse = Invocation(ReplaceTypes, ReplaceTypes.Input(changed.distinctBy { it.name })))
    }

    /**
     * Leaves the Blocks of the types sharing the routines of [typeName] that name [routine], which no Event is left of,
     * naming none, and returns those types as they were.
     */
    private fun unchooseRoutine(context: CommandContext, typeName: String, routine: String) = context.timerSharersOf(typeName).map(context::requireType)
        .filter { type -> type.events.any { event -> event.blocks.any { it.routineName == routine } } }
        .onEach { context.requireBlockTypes.put(it.withRoutineUnchosen(routine)) }

    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("eventIndex") val eventIndex: Int,
    )
}
