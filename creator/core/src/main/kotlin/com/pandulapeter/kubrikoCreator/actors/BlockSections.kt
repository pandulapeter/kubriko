/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

/**
 * Whether [this] Block starts a section, which runs up to its end Block.
 */
public val BlockDefinition.opensSection: Boolean
    get() = this is BlockDefinition.If || this is BlockDefinition.Repeat || this is BlockDefinition.WithActors

/**
 * The scope each of [blocks] runs in, all of them one Event's, whose scope is [this] one ([BlockScope.forEvent]): those in a
 * With Actors section reach the Actor it runs for as their other Actor. A With Actors Block itself runs outside its section.
 */
public fun BlockScope.scopesOf(blocks: List<BlockDefinition>): List<BlockScope> = valuesOf(blocks, outside = this, BlockScope::inSectionOf)

/**
 * A value for each of [blocks]: [outside] for those in no With Actors section, and what [inside] makes of the value around
 * a section for those in it.
 */
private fun <T> valuesOf(blocks: List<BlockDefinition>, outside: T, inside: (T, BlockDefinition.WithActors) -> T): List<T> {
    if (blocks.none { it is BlockDefinition.WithActors }) return List(blocks.size) { outside }
    val nesting = BlockNesting.of(blocks).first
    val sections = ArrayDeque(listOf(outside))
    return blocks.mapIndexed { index, block ->
        if (nesting[index].role == BlockNesting.Role.CLOSES) sections.removeLast()
        sections.last().also { value ->
            if (nesting[index].role == BlockNesting.Role.OPENS) sections.addLast(if (block is BlockDefinition.WithActors) inside(value, block) else value)
        }
    }
}

/**
 * The Actor type of the other Actor each Block of [event] reaches, or null where there is none or it may be any Actor.
 */
public fun otherActorTypesOf(event: EventDefinition): List<String?> =
    valuesOf(event.blocks, outside = event.otherActorType.takeIf { event.type == EventType.COLLISION }) { _, section -> section.actorType }

/**
 * Those of [blocks], one Event's, whose other Actor is the Event's: in no With Actors section, which has one of its own.
 */
public fun outsideWithActors(blocks: List<BlockDefinition>): List<BlockDefinition> =
    valuesOf(blocks, outside = true) { _, _ -> false }.let { isOutside -> blocks.filterIndexed { index, _ -> isOutside[index] } }

/**
 * Whether [this] Block reaches the other Actor: to move, draw, or remove it, bounce off it, or send to it, by giving it to a
 * hand-written function, or through a Property of one of [actorTypeNames]. A Kotlin Block may too.
 */
public fun BlockDefinition.reachesOther(actorTypeNames: Collection<String>): Boolean = needsOther ||
    (this is BlockDefinition.SendEvent && to == EventReceivers.OTHER) ||
    customBlockCalls.any { call -> call.arguments.any { it is BlockArgument.Actor && it.value == ActorValue.OTHER } } ||
    (listOfNotNull(propertyReference) + (this as? BlockDefinition.If)?.condition?.propertyReferences.orEmpty() + valuePropertyReferences).any { it.manager in actorTypeNames } ||
    (this is BlockDefinition.Log && PropertyPlaceholders.find(message).any { it.manager in actorTypeNames })

/**
 * Where a Block that needs another Actor goes in [blocks] unless it is placed by hand, the Event's scope being [this] one:
 * last, if there is another Actor there, otherwise last in the last With Actors section; null if it can't go anywhere.
 */
public fun BlockScope.indexWithOther(blocks: List<BlockDefinition>): Int? {
    if (scopeAfter(blocks).otherActor != null) return blocks.size
    val section = blocks.indices.lastOrNull { index -> (blocks[index] as? BlockDefinition.WithActors)?.let { inSectionOf(it).otherActor != null } == true } ?: return null
    return BlockNesting.sectionOf(blocks, section).last
}

/**
 * The scope a Block added after the last of [blocks] would run in, of the Event whose scope is [this] one.
 */
public fun BlockScope.scopeAfter(blocks: List<BlockDefinition>): BlockScope = scopesOf(blocks + BlockDefinition.Stop()).last()
