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

import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CustomBlockNaming
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventNaming
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.PropertyNaming
import com.pandulapeter.kubrikoCreator.actors.TimerNaming

/**
 * Where the generated code holds an Event's or a Block's code, so the generators and what decides the plugins a game uses
 * ([PluginUse], [PluginManagers]) agree: a Block left as a comment needs no plugin.
 */
internal object GeneratedCode {

    /**
     * Whether the code of [event] of a type of [kind] is generated: an Event the type can't have, or with what doesn't
     * exist (a key, the other Actor type among [actorTypeNames], or a Timer name), is left out, so the code compiles.
     */
    fun isGenerated(event: EventDefinition, kind: BlockTypeKind, actorTypeNames: Collection<String>) = event.type.isAvailableIn(kind) && when (event.type) {
        EventType.KEY_PRESSED, EventType.KEY_RELEASED, EventType.KEY_HELD -> event.trigger.key?.isKnown == true
        EventType.COLLISION, EventType.ACTOR_ADDED, EventType.ACTOR_REMOVED -> event.trigger.otherActorType in actorTypeNames
        EventType.TIMER_FINISHED -> event.trigger.timer?.let(TimerNaming::isValid) == true
        EventType.ADDED_TO_SCENE, EventType.EVERY_FRAME, EventType.EDGE_TOUCHED, EventType.LEFT_SCENE, EventType.REMOVED_FROM_SCENE, EventType.GAME_STARTED -> true
        EventType.CUSTOM_BLOCK -> isCustomBlockGenerated(event)
        EventType.CUSTOM_EVENT -> event.trigger.customEvent != null
    }

    /**
     * Whether the function of the custom Block [event] is generated: it has a name a function can have, and parameters
     * of the kinds a custom Block takes, named as Properties can be and each once.
     */
    fun isCustomBlockGenerated(event: EventDefinition) = event.trigger.customBlock?.let { isCustomBlockGenerated(it, event.parameters) } == true

    /**
     * Whether the function of a custom Block called [name] taking [parameters] is generated, as [isCustomBlockGenerated]
     * decides for its Event.
     */
    fun isCustomBlockGenerated(name: String, parameters: List<PropertyDefinition>) = CustomBlockNaming.isValid(name) && areParametersGenerated(parameters)

    private fun areParametersGenerated(parameters: List<PropertyDefinition>) =
        parameters.all { PropertyKind.of(it) in BlockArgument.PARAMETER_KINDS && PropertyNaming.validate(it.name, emptyList(), BlockTypeKind.ACTOR) == null } &&
            parameters.map { it.name.lowercase() }.distinct().size == parameters.size

    /**
     * Whether the functions sending and receiving [event] are generated: it has a name a custom Event can have, and
     * parameters of the kinds a custom Block takes, named as Properties can be and each once. A receiving Event of one
     * that isn't is left out before the code is generated ([CustomEventCode.withReceivable]).
     */
    fun isCustomEventGenerated(event: CustomEventDefinition) = CustomEventNaming.isValid(event.name) && areParametersGenerated(event.parameters)

    /**
     * Whether [block] in an Event of [eventType] of a type of [kind] may be generated as code rather than as a comment; one
     * that needs another Actor still isn't where there is none, but needs no plugin anywhere.
     */
    fun isGenerated(block: BlockDefinition, eventType: EventType, kind: BlockTypeKind) = BlockKind.of(block).isAvailableIn(eventType, kind, hasOther = true)
}
