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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockNaming
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.RoutineNaming
import com.pandulapeter.kubrikoCreator.actors.withEventInserted
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.keepingTypes
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * An Event copied with everything in it, into its own type or another. What only one Event of the type can be about is
 * another one's: a custom Block or a routine gets a free name where its own is taken, and the routine of a state goes to a
 * state without one. It has no description, since an agent copies an Event in the type's file.
 */
@OptIn(EditorMutation::class)
public object InsertEvent : WriteCommand<InsertEvent.Input> {
    override val name: String = "insert_event"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType, eventIndex = input.index)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateType(input.actorType, allowsProject = true)
        ?: Rejection(CommandProblem.PROJECT_TAKES_CUSTOM_BLOCKS).takeIf { input.actorType == ProjectCustomBlocks.TYPE_NAME && !input.event.type.isCustomBlock }
        ?: Rejection(CommandProblem.KOTLIN_BODY_NOT_COPIED, input.event.name.orEmpty()).takeIf { input.event.kotlinBody }
        ?: context.requireType(input.actorType).let { definition ->
            val event = context.copyIn(definition, input.event)
            validateEvent(event, context.scopeOf(definition))
                ?: context.validateLocalValuesIn(definition, event)
                ?: validateOneRoutinePerState(event, definition.events, definition.name)
                ?: (definition as? ActorTypeDefinition)?.let { context.validateFamilyWith(listOf(it.copy(events = it.events + event)), it.name) }
        }

    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = context.validateType(input.actorType, allowsProject = true)

    override fun followed(input: Input, type: FollowedType): Input? = type.eventGap(input.index)?.let { input.copy(actorType = type.now.name, index = it) }

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val definition = context.requireType(input.actorType)
        val event = context.copyIn(definition, input.event)
        return context.keepingTypes { context.requireBlockTypes.put(definition.withEventInserted(input.index.coerceIn(0, definition.events.size), event)) }
    }

    private fun CommandContext.copyIn(definition: BlockTypeDefinition, event: EventDefinition): EventDefinition = when (event.type) {
        EventType.CUSTOM_BLOCK -> event.copy(
            name = CustomBlockNaming.freeName(
                base = event.name?.takeIf { CustomBlockNaming.validate(it, emptyList()) == null } ?: CustomBlockNaming.DEFAULT_NAME,
                takenNames = familyCustomBlockNames(definition.name),
            ),
        )
        EventType.ROUTINE -> event.copy(routine = RoutineNaming.freeName(scopeOf(definition).routineNames, base = event.routine ?: RoutineNaming.DEFAULT_NAME))
        EventType.STATE_ROUTINE -> if (definition.events.any { it.type == event.type && it.state == event.state }) {
            event.copy(state = stateWithoutRoutine(model.family.statesOf(definition.name), definition.events) ?: event.state)
        } else {
            event
        }
        else -> event
    }

    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("index") val index: Int,
        @SerialName("event") val event: EventDefinition,
    )
}
