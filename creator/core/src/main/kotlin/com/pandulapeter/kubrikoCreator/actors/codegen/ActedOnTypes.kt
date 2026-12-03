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

import com.pandulapeter.kubrikoCreator.actors.ActingBlock
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventNaming
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.KotlinIdentifiers
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.otherActorTypesOf

/**
 * What the Blocks of a project do to their other Actors, by the type of those, so that only the classes acted on get what it
 * takes: a wall nothing moves doesn't start updating every frame. Where any Actor may be the other one, having sent the custom
 * Event the Blocks react to, it is each type whose Blocks or Kotlin send that, or every type if only hand-written Kotlin can,
 * as with an Event of a hand-written parent.
 *
 * @param types Every type of the project whose Blocks may act, with the shared custom Blocks merged into them.
 */
internal class ActedOnTypes(types: List<BlockTypeDefinition>, private val family: ActorTypeFamily, customEvents: List<CustomEventDefinition>, words: List<KotlinWord> = emptyList()) {

    private val acts: Map<String, Set<Act>> = HashMap<String, MutableSet<Act>>().also { acts ->
        val eventsWithSender = customEvents.filter { it.hasSender }.mapTo(HashSet()) { it.name }
        val senders = HashMap<String, List<String>>()
        val kotlinEvents = words.filter { it.isEvent }.associateBy { it.qualifiedName }
        val actorTypes = types.filterIsInstance<ActorTypeDefinition>().map { it.name }
        fun given(event: EventDefinition) = kotlinEvents[event.customEvent]?.otherActorIn(family)?.let { other -> other.actorType?.let(::listOf) ?: actorTypes }
        types.forEach { type ->
            type.events.filter { event -> event.blocks.any { it is ActingBlock && it.onOther } }.forEach { event ->
                val others = otherActorTypesOf(event)
                event.blocks.forEachIndexed { index, block ->
                    if (block is ActingBlock && block.onOther) {
                        val actedOn = others[index]?.let(::listOf) ?: given(event) ?: event.customEvent?.takeIf { it in eventsWithSender }?.let { name -> senders.getOrPut(name) { sendersOf(name, types) } }.orEmpty()
                        actedOn.forEach { acts.getOrPut(it, ::HashSet) += Act.of(block) }
                    }
                }
            }
        }
    }

    /**
     * What is done to the Actors of [actorType], as its own or its ancestors'.
     */
    fun actsOn(actorType: String): Set<Act> = if (acts.isEmpty()) emptySet() else (listOf(actorType) + family.ancestorsOf(actorType)).flatMapTo(HashSet()) { acts[it].orEmpty() }

    private fun sendersOf(event: String, types: List<BlockTypeDefinition>): List<String> {
        val actorTypes = types.filterIsInstance<ActorTypeDefinition>()
        val functions = setOf(CustomEventNaming.senderOf(event), CustomEventNaming.queuerOf(event))
        fun sends(block: BlockDefinition) = when (block) {
            is BlockDefinition.SendEvent -> block.event == event
            is BlockDefinition.Kotlin -> KotlinIdentifiers.find(block.code).any { it.name in functions }
            else -> false
        }
        // What a custom Block written in Kotlin does is in a file of the user's, so it may send any Event.
        return actorTypes.filter { type -> type.events.any { it.kotlinBody || it.blocks.any(::sends) } }.ifEmpty { actorTypes }.map { it.name }
    }

    /**
     * What a Block does to another Actor, as far as the code of that one's class differs for it.
     *
     * @param need What the class declares for it.
     */
    enum class Act(val need: BlockNeed? = null) {
        MOVE(BlockNeed.MOVEMENT),

        /** Which only changes the body every Actor has, so the class differs only if a collision mask has to follow. */
        JUMP,
        DRAW,
        SIZE(BlockNeed.SIZE),
        SCALE(BlockNeed.SCALE),
        ;

        companion object {
            fun of(block: ActingBlock) = when (block) {
                is BlockDefinition.SetVelocity, is BlockDefinition.AddToVelocity, is BlockDefinition.MoveInDirection, is BlockDefinition.Stop -> MOVE
                is BlockDefinition.JumpTo -> JUMP
                is BlockDefinition.SetColor, is BlockDefinition.SetOpacity, is BlockDefinition.ChangeOpacity -> DRAW
                is BlockDefinition.SetSize -> SIZE
                is BlockDefinition.SetScale, is BlockDefinition.ChangeScale -> SCALE
            }
        }
    }
}
