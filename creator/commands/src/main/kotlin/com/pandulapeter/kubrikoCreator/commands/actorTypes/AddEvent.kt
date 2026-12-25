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
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily.Companion.replaces
import com.pandulapeter.kubrikoCreator.actors.BeatNaming
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationNaming
import com.pandulapeter.kubrikoCreator.actors.CustomBlockNaming
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.RoutineNaming
import com.pandulapeter.kubrikoCreator.actors.TimerNaming
import com.pandulapeter.kubrikoCreator.actors.isAvailableIn
import com.pandulapeter.kubrikoCreator.actors.withEventInserted
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.conversations.takenEventNames
import com.pandulapeter.kubrikoCreator.commands.conversations.validateFitting
import com.pandulapeter.kubrikoCreator.commands.keepingTypes
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object AddEvent : WriteCommand<AddEvent.Input> {
    override val name: String = "add_event"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType, eventIndex = input.index ?: context.blockTypes?.get(input.actorType)?.events?.lastIndex)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateType(input.actorType, allowsProject = true)
        ?: validateFitting(input.actorType, listOf(input.type))
        // A project custom Block may not share a name with any Actor type's, which the type's scope can't tell.
        ?: input.name?.takeIf { input.actorType == ProjectCustomBlocks.TYPE_NAME }?.let { CustomBlockNaming.validate(it, context.familyCustomBlockNames(ProjectCustomBlocks.TYPE_NAME))?.let(::Rejection) }
        ?: context.requireType(input.actorType).let { definition ->
            val event = context.newEventOf(definition, input)
            val scope = context.scopeOf(definition)
            // A custom Block taking its family's name is for validateFamilyWith to judge.
            (if (event.type.isCustomBlock) validateEvent(event, scope) else validateEvent(event, scope, context.takenEventNames(definition.name, event.type)))
                ?: validateOneRoutinePerState(event, definition.events, definition.name)
                ?: (if (event.type.isCustomBlock) validateCustomBlockDetails(event) else null)
                ?: (definition as? ActorTypeDefinition)?.let { context.validateFamilyWith(listOf(it.copy(events = it.events + event)), it.name) }
        }

    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = context.validateType(input.actorType, allowsProject = true)

    override fun followed(input: Input, type: FollowedType): Input? = input.copy(actorType = type.now.name, index = input.index?.let { type.eventGap(it) ?: return null })

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val definition = context.requireType(input.actorType)
        val eventIndex = input.index?.coerceIn(0, definition.events.size) ?: definition.events.size
        val event = context.newEventOf(definition, input)
        return context.keepingTypes { context.requireBlockTypes.put(definition.withEventInserted(eventIndex, event)) }
    }

    /**
     * The Event [input] adds to [definition], running first what it replaces of the parent's if it should
     * ([Input.runsParentEvent]).
     */
    private fun CommandContext.newEventOf(definition: BlockTypeDefinition, input: Input): EventDefinition {
        val event = input.eventIn(takenEventNames(definition.name, input.type), startingStateOf(definition, input.type), scopeOf(definition).routineNames)
        val isParentEventMissing = input.runsParentEvent && BlockDefinition.RunParentEvent !in event.blocks && takesPlaceOfParentEvent(definition, event)
        return if (isParentEventMissing) event.copy(blocks = listOf(BlockDefinition.RunParentEvent) + event.blocks) else event
    }

    /**
     * Whether [event] would be the first of [definition]'s to replace a parent's Event, and can run that one: a routine
     * replaces its parent's as a whole.
     */
    private fun CommandContext.takesPlaceOfParentEvent(definition: BlockTypeDefinition, event: EventDefinition): Boolean {
        val family = model.family
        val inherited = family.parentOf(definition.name)?.let { family.eventsOf(it) }.orEmpty()
        return inherited.any { event.replaces(it) } &&
            definition.events.none { it.replaces(event) } &&
            BlockDefinition.RunParentEvent.isAvailableIn(event.type, definition.kind, hasOther = false)
    }

    /**
     * The Event the input describes, a custom Block or conversation named after none of [takenNames] ([takenEventNames]) unless it is
     * given a name, one about a state about [startingState] unless it names another, and a routine named after none of
     * [routineNames] (its family's) unless it is given a name.
     */
    private fun Input.eventIn(takenNames: List<String>, startingState: String?, routineNames: List<String>) = EventDefinition(
        type = type,
        key = key ?: KeyChoice.SPACE.takeIf { type.takesKey },
        otherActorType = otherActorType,
        customEvent = customEvent,
        timer = timer ?: TimerNaming.DEFAULT_NAME.takeIf { type == EventType.TIMER_FINISHED },
        state = state ?: startingState.takeIf { type.isAboutState },
        group = group,
        routine = routine ?: RoutineNaming.freeName(routineNames).takeIf { type == EventType.ROUTINE },
        name = name ?: when {
            type.isCustomBlock -> CustomBlockNaming.freeName(CustomBlockNaming.DEFAULT_NAME, takenNames)
            type == EventType.BEAT -> BeatNaming.freeName(BeatNaming.DEFAULT_NAME, takenNames)
            type == EventType.CONVERSATION -> ConversationNaming.freeName(ConversationNaming.DEFAULT_NAME, takenNames)
            else -> null
        },
        description = description,
        parameters = parameters,
        result = result,
        blocks = blocks,
    )

    /**
     * The state a new Event of [type] is about unless it names one: the first, or for a routine the first without one, if
     * there is one without an inherited one too, whose place the new one would take.
     */
    private fun CommandContext.startingStateOf(definition: BlockTypeDefinition, type: EventType) = (definition as? ActorTypeDefinition)?.let {
        val family = model.family
        val states = family.statesOf(it.name)
        val withoutRoutine = if (type.isRoutine) stateWithoutRoutine(states, family.eventsOf(it.name)) ?: stateWithoutRoutine(states, it.events) else null
        withoutRoutine ?: states.firstOrNull()
    }

    /**
     * @param runsParentEvent Whether the Event starts by running the parent's if it takes the place of one, as everything the
     *   user adds does, so that nothing the parent's does is lost without a word.
     */
    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("type") val type: EventType,
        @SerialName("key") val key: KeyChoice? = null,
        @SerialName("otherActorType") val otherActorType: String? = null,
        @SerialName("customEvent") val customEvent: String? = null,
        @SerialName("timer") val timer: String? = null,
        @SerialName("state") val state: String? = null,
        @SerialName("group") val group: String? = null,
        @SerialName("routine") val routine: String? = null,
        @SerialName("name") val name: String? = null,
        @SerialName("description") val description: String? = null,
        @SerialName("parameters") val parameters: List<PropertyDefinition> = emptyList(),
        @SerialName("result") val result: CustomBlockResult? = null,
        @SerialName("blocks") val blocks: List<BlockDefinition> = emptyList(),
        @SerialName("index") val index: Int? = null,
        @SerialName("runsParentEvent") val runsParentEvent: Boolean = false,
    )
}
