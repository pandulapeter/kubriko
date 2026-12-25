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
 * wouldn't: where their other Actor is another one, where the parent's local values would keep what they were, where a
 * parameter the parent's Event changes is still read after it, or where the parent's Event may end early, which would end
 * this one's too (as several of one kind do once one of them removes the Actor).
 *
 * @param customEvents The project's custom Events, whose parameters the Events receiving them can change.
 */
public fun ActorTypeFamily.withoutParent(name: String, customEvents: List<CustomEventDefinition>): ActorTypeDefinition? {
    val child = definitionOf(name) ?: return null
    val parent = parentOf(name)?.let(::definitionOf) ?: return child
    val grandparent = parentOf(parent.name)
    val takenNames = familyOf(rootOf(name)).flatMap { member -> definitionOf(member)?.properties.orEmpty().map { it.name } }
    val events = child.events.map { event ->
        val inherited = parent.events.filter { event.replaces(it) }
        when {
            inherited.isEmpty() || BlockDefinition.RunParentEvent !in event.blocks -> event
            inherited.size > 1 -> return null
            else -> event.withParentEventCopied(inherited.single(), event.parametersIn(customEvents).map { it.name }, takenNames) ?: return null
        }
    }
    val ownProperties = child.properties.associateBy { it.name }
    val inheritedNames = parent.properties.mapTo(HashSet()) { it.name }
    return child.copy(
        parent = grandparent ?: parent.parent?.takeIf(KotlinParent::isNamedBy),
        shape = child.shape ?: parent.shape,
        sprite = (child.sprite ?: parent.sprite).takeUnless { it.isNullOrEmpty() && grandparent == null },
        color = child.color ?: parent.color,
        tintsSprite = child.tintsSprite ?: parent.tintsSprite,
        width = child.width ?: parent.width,
        height = child.height ?: parent.height,
        isSolid = child.isSolid ?: parent.isSolid,
        sleepsFarAway = child.sleepsFarAway ?: parent.sleepsFarAway,
        staysBetweenScenes = child.staysBetweenScenes ?: parent.staysBetweenScenes,
        properties = parent.properties.map { ownProperties[it.name] ?: it } + child.properties.filter { it.name !in inheritedNames },
        states = (parent.states + child.states).distinct(),
        carriedActors = (parent.carriedActors + child.carriedActors).distinctBy { it.state },
        events = inRuleGroupOrder(parent.events.filter { inherited -> child.events.none { it.replaces(inherited) } }.map { it.asNew() } + events, ruleGroupsOf(name))
            .map { event -> if (grandparent == null) event.withBlocksKept(isKept = { event.blocks[it] != BlockDefinition.RunParentEvent }) else event },
    )
}

/**
 * [events] with the Decide the state Events among them ordered by their groups as [groups] reads them, each in the place
 * one of them had, so the rules are read as before.
 */
private fun inRuleGroupOrder(events: List<EventDefinition>, groups: List<String?>): List<EventDefinition> {
    val rules = events.filter { it.type == EventType.DECIDE_STATE }.sortedBy { groups.indexOf(it.trigger.group) }.iterator()
    return events.map { if (it.type == EventType.DECIDE_STATE) rules.next() else it }
}

/**
 * [this] Event with the Blocks of [inherited], the parent's it replaces, in place of the Blocks running it, or null if they
 * would do something else there. Its local values come along, named unlike [takenNames] and this Event's own values,
 * [parameters] among them.
 */
private fun EventDefinition.withParentEventCopied(inherited: EventDefinition, parameters: List<String>, takenNames: List<String>): EventDefinition? {
    val calls = blocks.indices.filter { blocks[it] == BlockDefinition.RunParentEvent }
    val sections = calls.flatMap { call -> blocks.indices.filter { it < call && blocks[it].opensSection && call in BlockNesting.sectionOf(blocks, it) } }.map { blocks[it] }
    val runsAgain = calls.size > 1 || sections.any { it.isRepeating }
    if (sections.any { it is BlockDefinition.WithActors } || (runsAgain && inherited.locals.isNotEmpty()) || inherited.mayEndEarly) return null
    if ((runsAgain || calls.single() < blocks.lastIndex) && parameters.any(inherited::changesOwnValue)) return null
    val names = (takenNames + locals.map { it.name } + parameters).mapTo(HashSet()) { it.lowercase() }
    val copied = inherited.locals.fold(inherited) { event, local ->
        val free = if (local.name.lowercase() in names) {
            generateSequence(2) { it + 1 }.map { local.name + it }.first { it.lowercase() !in names && event.locals.none { other -> other.name.equals(it, ignoreCase = true) } }
        } else {
            local.name
        }
        names += free.lowercase()
        if (free == local.name) event else event.copy(locals = event.locals.map { if (it.name == local.name) it.withName(free) else it }).withOwnValueRenamed(local.name, free)
    }
    val (nesting, openSections) = BlockNesting.of(copied.blocks)
    val inPlace = copied.blocks.filterIndexed { index, _ -> nesting[index].role != BlockNesting.Role.STRAY } + List(openSections) { BlockDefinition.End }
    return withBlocksExpanded { if (it == BlockDefinition.RunParentEvent) inPlace else null }.copy(locals = locals + copied.locals)
}

private fun EventDefinition.parametersIn(customEvents: List<CustomEventDefinition>) = when {
    type.isCustomBlock -> parameters
    type.isCustomEvent -> customEvents.firstOrNull { it.name == customEvent }?.parameters.orEmpty()
    else -> emptyList()
}

/**
 * Whether a Block may end the Event before its last one: a Result Block, or Kotlin that returns.
 */
private val EventDefinition.mayEndEarly
    get() = blocks.any { it is BlockDefinition.ResultNumber || it is BlockDefinition.ResultText || it is BlockDefinition.ResultToggle || (it is BlockDefinition.Kotlin && RETURN in it.code) }

private const val RETURN = "return"
