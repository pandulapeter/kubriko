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
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockNaming
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.TimerNaming
import com.pandulapeter.kubrikoCreator.actors.withEventInserted
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Descriptions
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object AddEvent : WriteCommand<AddEvent.Input> {
    override val name: String = "add_event"
    override val description: String = "Adds an Event to a block-built Actor type or Manager type, optionally with its Blocks. A key Event reacts to the space key unless another key is given. " +
        "A customBlock is the type's own Block, like GameMaker's scripts: Blocks run wherever a callBlock Block calls it, so a run of Blocks used in several places is written once."
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType, eventIndex = input.index ?: context.blockTypes?.get(input.actorType)?.events?.lastIndex)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateType(input.actorType, allowsProject = true)
        ?: Rejection(CommandProblem.PROJECT_TAKES_CUSTOM_BLOCKS).takeIf { input.actorType == ProjectCustomBlocks.TYPE_NAME && !input.type.isCustomBlock }
        // A project custom Block may not share a name with any Actor type's, which the type's scope can't tell.
        ?: input.name?.takeIf { input.actorType == ProjectCustomBlocks.TYPE_NAME }?.let { CustomBlockNaming.validate(it, context.familyCustomBlockNames(ProjectCustomBlocks.TYPE_NAME))?.let(::Rejection) }
        ?: context.requireType(input.actorType).let { definition ->
            val event = input.eventIn(context.familyCustomBlockNames(definition.name))
            validateEvent(event, context.scopeOf(definition))
                ?: if (event.type.isCustomBlock && definition is ActorTypeDefinition) context.validateFamilyCustomBlocksWith(definition.copy(events = definition.events + event)) else null
        }

    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = context.validateType(input.actorType, allowsProject = true)

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val definition = context.requireType(input.actorType)
        val eventIndex = input.index?.coerceIn(0, definition.events.size) ?: definition.events.size
        context.requireBlockTypes.put(definition.withEventInserted(eventIndex, input.eventIn(context.familyCustomBlockNames(definition.name))))
        return Applied(inverse = Invocation(RemoveEvent, RemoveEvent.Input(input.actorType, eventIndex)))
    }

    /**
     * The Event the input describes, a custom Block named after none of [customBlockNames] (its family's) unless it is
     * given a name.
     */
    private fun Input.eventIn(customBlockNames: List<String>) = EventDefinition(
        type = type,
        key = key ?: KeyChoice.SPACE.takeIf { type.takesKey },
        otherActorType = otherActorType,
        customEvent = customEvent,
        timer = timer ?: TimerNaming.DEFAULT_NAME.takeIf { type == EventType.TIMER_FINISHED },
        name = name ?: if (type.isCustomBlock) CustomBlockNaming.freeName(CustomBlockNaming.DEFAULT_NAME, customBlockNames) else null,
        description = customBlockDescription,
        parameters = parameters,
        result = result,
        blocks = blocks,
    )

    @Serializable
    public data class Input(
        @Description("The name of the Actor type or Manager type, or project for a shared custom Block.")
        @SerialName("actorType") val actorType: String,
        @Description("When the Event happens.")
        @SerialName("type") val type: EventType,
        @Description("The key a key Event (keyPressed, keyReleased, keyHeld) reacts to, " + KeyChoice.DESCRIPTION + " Spacebar unless another one is given.")
        @SerialName("key") val key: KeyChoice? = null,
        @Description("The Actor type a collision, actorAdded, or actorRemoved Event reacts to. Only those have one.")
        @SerialName("otherActorType") val otherActorType: String? = null,
        @Description("The custom Event a customEvent Event receives, whose parameters its Blocks read like Properties. Only customEvent Events have one.")
        @SerialName("customEvent") val customEvent: String? = null,
        @Description("The name of the Timer a timerFinished Event reacts to, like spawnEnemy: a letter, then letters and digits, starting lowercase; timer unless another one is given. Only timerFinished Events have one.")
        @SerialName("timer") val timer: String? = null,
        @Description("A customBlock's name, like explode, which callBlock Blocks call it by; doSomething unless another one is given. A child's customBlock of its parent's name replaces it, taking the same parameters.")
        @SerialName("name") val name: String? = null,
        @Description("What a customBlock does, in one short line.")
        @SerialName("description") val customBlockDescription: String? = null,
        @Description("A customBlock's parameters (number, text, toggle, color, actorType, sound, music, scene, or key, not named like the type's Properties), which its Blocks read like Properties; a call leaving one out gives its initialValue.")
        @SerialName("parameters") val parameters: List<PropertyDefinition> = emptyList(),
        @Description("What a customBlock works out for number or text values (of the type result) and result conditions, ended by a Result Block of its kind; none if left out.")
        @SerialName("result") val result: CustomBlockResult? = null,
        @Description("The Blocks the Event runs, in order.")
        @SerialName("blocks") val blocks: List<BlockDefinition> = emptyList(),
        @Description("Where the Event goes in the Event list, starting from 0. Last if left out.")
        @SerialName("index") val index: Int? = null,
    )
}
