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
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventNaming
import com.pandulapeter.kubrikoCreator.actors.CustomEvents
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventReceivers
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.SCENES_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.OtherActorCode.OTHER

/**
 * How custom Events are sent and received: a type receiving one has a public function for it ([handlerOf]), and a Send
 * Block calls the one `GeneratedScenes` declares for it ([CustomEventDelivery]), which calls every receiver's directly,
 * so a send allocates nothing and runs its receivers before the Block after it. A Send from an Actor's added Event, which
 * runs on Kubriko's own thread, is queued and sent at the start of the next frame instead, stamped with the Scene the Actor
 * was added in, so that one of a Scene that ended meanwhile is dropped.
 */
internal object CustomEventCode {

    fun handlerName(event: String) = CustomEventNaming.handlerOf(event)

    fun sendFunction(event: String) = CustomEventNaming.senderOf(event)

    fun queueFunction(event: String) = CustomEventNaming.queuerOf(event)

    /**
     * The receivers' value of `GeneratedScenes` for every Manager type and Actor receiving it.
     */
    const val TO_EVERYONE = "SEND_TO_EVERYONE"

    /**
     * The receivers' value of `GeneratedScenes` for the one Actor a send names.
     */
    const val TO_ONE = "SEND_TO_ONE"

    /**
     * The receivers' value of `GeneratedScenes` for the Actors of [actorType]: `SEND_TO_ACTORS_BIG_BRICK` for `BigBrick`,
     * which keeps the prefix so that no type's name gives [TO_EVERYONE] or [TO_ONE].
     */
    fun toActorsOf(actorType: String) = "SEND_TO_" + ActorCountCode.constantOf(actorType)

    /**
     * The function receiving [event]: its sender first, as `other`, if it has one, then its parameters.
     */
    fun handlerOf(event: CustomEventDefinition) = functionOf(event, handlerName(event.name), otherClass = ACTOR).copy(isCustomEvent = true)

    /**
     * The function called [name] that takes what [event] gives, with its sender as one of [otherClass].
     */
    fun functionOf(event: CustomEventDefinition, name: String, otherClass: String) = EventFunctions.Function(
        signature = (listOfNotNull("$OTHER: $otherClass".takeIf { event.hasSender }) + event.parameters.map { "${it.name}: ${PropertyKind.of(it).kotlinType}" })
            .joinToString(prefix = "$name(", postfix = ")"),
        call = (listOfNotNull(OTHER.takeIf { event.hasSender }) + event.parameters.map { it.name }).joinToString(prefix = "$name(", postfix = ")"),
        imports = importsOf(event.parameters) + listOfNotNull(ACTOR_IMPORT.takeIf { event.hasSender && otherClass == ACTOR }),
    )

    /**
     * What a function taking [parameters], or declaring them as its local values, imports for their types.
     */
    fun importsOf(parameters: List<PropertyDefinition>) = listOfNotNull(
        ColorValueCode.IMPORT.takeIf { parameters.any { it is PropertyDefinition.Color } },
        BlockCodeGenerator.KEY_IMPORT.takeIf { parameters.any { it is PropertyDefinition.Key } },
    ).toSet()

    /**
     * [types] with every customEvent Event naming no custom Event of [customEvents] whose code is generated, nor an Event
     * among [words] that the type has, left unchosen, so that no code is generated for it and no class receives what nothing sends,
     * and with what its routines wait for received too ([WaitingForEventCode]).
     */
    fun withReceivable(types: List<BlockTypeDefinition>, customEvents: List<CustomEventDefinition>, words: List<KotlinWord> = emptyList()): List<BlockTypeDefinition> {
        val names = customEvents.filter(GeneratedCode::isCustomEventGenerated).mapTo(HashSet()) { it.name }
        val family = ActorTypeFamily(types.filterIsInstance<ActorTypeDefinition>())
        return types.map { type ->
            fun isUnknown(event: EventDefinition) = event.type.isCustomEvent && event.customEvent != null && event.customEvent !in names &&
                words.none { it.isEvent && it.qualifiedName == event.customEvent && it.fits(type, family) }
            val known = if (type.events.none(::isUnknown)) type else type.withEvents(type.events.map { if (isUnknown(it)) it.copy(customEvent = null) else it })
            with(WaitingForEventCode) { known.receivingAwaited(names, family) }
        }
    }

    /**
     * The code of a Send Block in an Event of [eventType]: a call of the function `GeneratedScenes` sends its custom Event
     * through, with the receivers, the one Actor it names (or null), the sender, and every parameter in its order, given
     * what the Block says or its starting value. One that can't be sent from where it is becomes a comment.
     */
    fun send(block: BlockDefinition.SendEvent, eventType: EventType, scope: BlockScope): BlockCode {
        if (block.event.isEmpty()) return comment("// Choose a custom Event for this Block.")
        val event = scope.customEvents[block.event]?.takeIf(GeneratedCode::isCustomEventGenerated)
            ?: return comment("// There is no custom Event called ${block.event} to send.")
        if (event.hasSender && scope.kind != BlockTypeKind.ACTOR) return comment("// Only an Actor type can send ${event.name}, which tells who sent it.")
        val receivers = when (block.to) {
            EventReceivers.EVERYONE -> TO_EVERYONE
            EventReceivers.OTHER, EventReceivers.THIS -> TO_ONE
            EventReceivers.ACTORS_OF_TYPE -> block.actorType?.takeIf { scope.actorTypeOf(it) != null }?.let(::toActorsOf)
                ?: return comment("// Choose the Actor type whose Actors receive ${event.name}.")
        }
        val actor = when (block.to) {
            EventReceivers.EVERYONE, EventReceivers.ACTORS_OF_TYPE -> "null"
            EventReceivers.OTHER -> if (scope.otherActor != null) OTHER else return comment("// There is no other Actor to send to here.")
            EventReceivers.THIS -> if (scope.kind == BlockTypeKind.ACTOR) "this" else return comment("// Only an Actor type can send a custom Event to itself.")
        }
        val isQueued = CustomEvents.isSentNextFrame(eventType, scope.kind)
        val function = if (isQueued) queueFunction(event.name) else sendFunction(event.name)
        val arguments = listOfNotNull(ScenesCodeGenerator.SCENE_CHANGES_WHEN_ADDED_FIELD.takeIf { isQueued }, "${ScenesCodeGenerator.SCENES_NAME}.$receivers", actor) + listOfNotNull("this".takeIf { event.hasSender }) +
            CustomBlockCallCode.argumentsOf(event.parameters, block.arguments, scope)
        return BlockCode(
            lines = listOf("$SCENES_FIELD.$function(${arguments.joinToString()})"),
            needs = setOfNotNull(BlockNeed.SCENES, BlockNeed.SCENE_STAMP.takeIf { isQueued }),
            imports = importsOf(event.parameters),
        )
    }

    private fun comment(line: String) = BlockCode(listOf(line))

    const val ACTOR = "Actor"
    const val ACTOR_IMPORT = "com.pandulapeter.kubriko.actor.Actor"
}
