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
import com.pandulapeter.kubrikoCreator.actors.otherActorTypesOf

/**
 * What the Blocks of a project do to their other Actors, by the type of those, so that only the classes acted on get what it
 * takes: a wall nothing moves doesn't start updating every frame. Where any Actor may be the other one, having sent the custom
 * Event the Blocks react to, it is each type sending that.
 *
 * @param types Every type of the project whose Blocks may act, with the shared custom Blocks merged into them.
 */
internal class ActedOnTypes(types: List<BlockTypeDefinition>, private val family: ActorTypeFamily, customEvents: List<CustomEventDefinition>) {

    private val acts: Map<String, Set<Act>> = HashMap<String, MutableSet<Act>>().also { acts ->
        val eventsWithSender = customEvents.filter { it.hasSender }.mapTo(HashSet()) { it.name }
        val senders by lazy(LazyThreadSafetyMode.NONE) { sendersOf(types) }
        types.forEach { type ->
            type.events.filter { event -> event.blocks.any { it is ActingBlock && it.onOther } }.forEach { event ->
                val others = otherActorTypesOf(event)
                event.blocks.forEachIndexed { index, block ->
                    if (block is ActingBlock && block.onOther) {
                        val actedOn = others[index]?.let(::listOf) ?: event.customEvent?.takeIf { it in eventsWithSender }?.let { senders[it] }.orEmpty()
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

    private fun sendersOf(types: List<BlockTypeDefinition>): Map<String, Set<String>> = HashMap<String, MutableSet<String>>().also { senders ->
        types.filterIsInstance<ActorTypeDefinition>().forEach { type ->
            type.events.forEach { event -> event.blocks.forEach { if (it is BlockDefinition.SendEvent) senders.getOrPut(it.event, ::HashSet) += type.name } }
        }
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
