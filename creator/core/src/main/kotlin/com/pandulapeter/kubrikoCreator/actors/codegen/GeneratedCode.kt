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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BeatNaming
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.ConversationNaming
import com.pandulapeter.kubrikoCreator.actors.CustomBlockNaming
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventNaming
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.PropertyNaming
import com.pandulapeter.kubrikoCreator.actors.RoutineNaming
import com.pandulapeter.kubrikoCreator.actors.RuleGroupNaming
import com.pandulapeter.kubrikoCreator.actors.StateNaming
import com.pandulapeter.kubrikoCreator.actors.TimerNaming
import com.pandulapeter.kubrikoCreator.actors.isAvailableIn

/**
 * Where the generated code holds an Event's or a Block's code, so the generators and what decides the plugins a game uses
 * ([PluginUse], [PluginManagers]) agree: a Block left as a comment needs no plugin.
 */
internal object GeneratedCode {

    /**
     * Whether the code of [event] of a type of [kind] is generated: an Event the type can't have, or with what doesn't
     * exist (a key, the other Actor type among [actorTypeNames], a Timer or routine name, a state among [stateNames],
     * those of the type's family, or a group of rules a function can be named after), or a conversation's name, is left out, so the code compiles.
     */
    fun isGenerated(event: EventDefinition, kind: BlockTypeKind, actorTypeNames: Collection<String>, stateNames: Collection<String>) =
        hasCodeIn(event.type, kind) && isStateGenerated(event, kind, stateNames) && when (event.type) {
            EventType.KEY_PRESSED, EventType.KEY_RELEASED, EventType.KEY_HELD -> event.trigger.key?.isKnown == true
            EventType.COLLISION, EventType.ACTOR_ADDED, EventType.ACTOR_REMOVED -> event.trigger.otherActorType in actorTypeNames
            EventType.TIMER_FINISHED -> event.trigger.timer?.let(TimerNaming::isValid) == true
            EventType.ADDED_TO_SCENE, EventType.EVERY_FRAME, EventType.EDGE_TOUCHED, EventType.LEFT_SCENE, EventType.REMOVED_FROM_SCENE, EventType.GAME_STARTED,
            EventType.OFFER_INTERACTION, EventType.IN_REACH, EventType.OUT_OF_REACH, EventType.INTERACTED_WITH, EventType.CONVERSATION_STARTED, EventType.CONVERSATION_ENDED,
            -> true
            EventType.DECIDE_STATE -> event.trigger.group?.let(RuleGroupNaming::isValid) != false
            EventType.CUSTOM_BLOCK -> isCustomBlockGenerated(event, kind, actorTypeNames)
            EventType.CUSTOM_EVENT -> event.trigger.customEvent != null
            EventType.STATE_STARTED, EventType.STATE_ENDED, EventType.STATE_ROUTINE -> event.trigger.state != null
            EventType.ROUTINE -> event.trigger.routine?.let(RoutineNaming::isValid) == true
            EventType.BEAT -> event.trigger.beat?.let(BeatNaming::isValid) == true
            EventType.CONVERSATION -> event.name?.let(ConversationNaming::isValid) == true && event.otherActorType.let { it == null || it in actorTypeNames }
        }

    /**
     * Whether a class made of a type of [kind] can hold the code of an Event of [eventType]: a conversation's is in that of the
     * Manager type standing in for them all, though no type of the project's can have one.
     */
    fun hasCodeIn(eventType: EventType, kind: BlockTypeKind) = eventType.isAvailableIn(kind) || (eventType == EventType.CONVERSATION && kind == BlockTypeKind.MANAGER)

    /**
     * Whether the state [event] is about or limited to, if any, is one of [stateNames], which only Actor types have.
     */
    private fun isStateGenerated(event: EventDefinition, kind: BlockTypeKind, stateNames: Collection<String>) =
        event.trigger.state.let { state -> state == null || (kind == BlockTypeKind.ACTOR && state in stateNames && StateNaming.isValid(state)) }

    /**
     * The states the Events of [definition] may be about or limited to: those of its family, whose base class declares
     * them all, and none in a Manager type.
     */
    fun stateNamesOf(definition: BlockTypeDefinition, family: ActorTypeFamily): List<String> =
        if (definition is ActorTypeDefinition) family.familyStatesOf(definition.name).ifEmpty { definition.states.distinct() } else emptyList()

    /**
     * Whether the function of the custom Block [event] of a type of [kind] is generated: it has a name a function can
     * have, parameters of the kinds a custom Block takes, each named once and as one in such a type can be, and another Actor
     * only of one of [actorTypeNames].
     */
    fun isCustomBlockGenerated(event: EventDefinition, kind: BlockTypeKind, actorTypeNames: Collection<String>) =
        event.trigger.customBlock?.let { isCustomBlockGenerated(it, event.parameters, kind) } == true && event.trigger.otherActorType.let { it == null || it in actorTypeNames }

    /**
     * Whether the function of a custom Block called [name] taking [parameters] is generated, as [isCustomBlockGenerated]
     * decides for its Event.
     */
    fun isCustomBlockGenerated(name: String, parameters: List<PropertyDefinition>, kind: BlockTypeKind) =
        CustomBlockNaming.isValid(name) && areParametersGenerated(parameters, kind)

    private fun areParametersGenerated(parameters: List<PropertyDefinition>, kind: BlockTypeKind) =
        parameters.all { PropertyKind.of(it) in BlockArgument.PARAMETER_KINDS && PropertyNaming.validateLocal(it.name, emptyList(), kind) == null } &&
            parameters.map { it.name.lowercase() }.distinct().size == parameters.size

    /**
     * Whether the functions sending and receiving [event] are generated: it has a name a custom Event can have, and
     * parameters of the kinds a custom Block takes, named as Properties can be and each once. A receiving Event of one
     * that isn't is left out before the code is generated ([CustomEventCode.withReceivable]).
     */
    fun isCustomEventGenerated(event: CustomEventDefinition) = CustomEventNaming.isValid(event.name) && areParametersGenerated(event.parameters, BlockTypeKind.ACTOR)

    /**
     * Whether [block] in an Event of [eventType] of a type of [kind] may be generated as code rather than as a comment; one
     * that needs another Actor still isn't where there is none, but needs no plugin anywhere.
     */
    fun isGenerated(block: BlockDefinition, eventType: EventType, kind: BlockTypeKind) = block.isAvailableIn(eventType, kind, hasOther = true)
}
