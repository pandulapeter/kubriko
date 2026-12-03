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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily.Companion.replaces

/**
 * The Actor type [name] with what it inherits from its parent itself copied into it, its parent's parent taking the
 * parent's place, so that it does the same without it; null if one of its Events runs its parent's in a way copied Blocks
 * wouldn't: where their other Actor is another one, where the parent's local values would keep what they were, or where the
 * parent's Event may end early, which would end this one's too.
 */
public fun ActorTypeFamily.withoutParent(name: String): ActorTypeDefinition? {
    val child = definitionOf(name) ?: return null
    val parent = parentOf(name)?.let(::definitionOf) ?: return child
    val grandparent = parentOf(parent.name)
    val takenNames = familyOf(rootOf(name)).flatMapTo(HashSet()) { member -> definitionOf(member)?.properties.orEmpty().map { it.name } }
    val events = child.events.map { event ->
        val inherited = parent.events.firstOrNull { event.replaces(it) }
        if (inherited == null) event else event.withParentEventCopied(inherited, takenNames) ?: return null
    }
    val ownProperties = child.properties.associateBy { it.name }
    val inheritedNames = parent.properties.mapTo(HashSet()) { it.name }
    return child.copy(
        parent = grandparent,
        shape = child.shape ?: parent.shape,
        sprite = (child.sprite ?: parent.sprite).takeUnless { it.isNullOrEmpty() && grandparent == null },
        color = child.color ?: parent.color,
        tintsSprite = child.tintsSprite ?: parent.tintsSprite,
        width = child.width ?: parent.width,
        height = child.height ?: parent.height,
        properties = parent.properties.map { ownProperties[it.name] ?: it } + child.properties.filter { it.name !in inheritedNames },
        events = (parent.events.filter { inherited -> child.events.none { it.replaces(inherited) } } + events)
            .map { event -> if (grandparent == null) event.copy(blocks = event.blocks.filter { it != BlockDefinition.RunParentEvent }) else event },
    )
}

/**
 * [this] Event with the Blocks of [inherited], the parent's it replaces, in place of the Blocks running it, or null if they
 * would do something else there. Its local values come along, named unlike [takenNames] and this Event's own values.
 */
private fun EventDefinition.withParentEventCopied(inherited: EventDefinition, takenNames: Set<String>): EventDefinition? {
    val calls = blocks.indices.filter { blocks[it] == BlockDefinition.RunParentEvent }
    if (calls.isEmpty()) return this
    val sections = calls.flatMap { call -> blocks.indices.filter { it < call && blocks[it].opensSection && call in BlockNesting.sectionOf(blocks, it) } }.map { blocks[it] }
    val runsAgain = calls.size > 1 || sections.any { it is BlockDefinition.Repeat }
    if (sections.any { it is BlockDefinition.WithActors } || (runsAgain && inherited.locals.isNotEmpty()) || inherited.mayEndEarly) return null
    val names = (takenNames + (locals + parameters).map { it.name }).toHashSet()
    val copied = inherited.locals.fold(inherited) { event, local ->
        val free = if (local.name in names) generateSequence(2) { it + 1 }.map { local.name + it }.first { it !in names && event.locals.none { other -> other.name == it } } else local.name
        names += free
        if (free == local.name) event else event.copy(locals = event.locals.map { if (it.name == local.name) it.withName(free) else it }).withOwnValueRenamed(local.name, free)
    }
    val (nesting, openSections) = BlockNesting.of(copied.blocks)
    val inPlace = copied.blocks.filterIndexed { index, _ -> nesting[index].role != BlockNesting.Role.STRAY } + List(openSections) { BlockDefinition.End }
    return copy(
        locals = locals + copied.locals,
        blocks = blocks.flatMap { if (it == BlockDefinition.RunParentEvent) inPlace else listOf(it) },
    )
}

/**
 * Whether a Block may end the Event before its last one: a Result Block, or Kotlin that returns.
 */
private val EventDefinition.mayEndEarly
    get() = blocks.any { it is BlockDefinition.ResultNumber || it is BlockDefinition.ResultText || it is BlockDefinition.ResultToggle || (it is BlockDefinition.Kotlin && RETURN in it.code) }

private const val RETURN = "return"
