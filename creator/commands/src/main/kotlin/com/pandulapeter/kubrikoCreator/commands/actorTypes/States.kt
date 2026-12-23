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
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.reachesItsOther
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames

/**
 * The states of the family of the Actor type [typeName], which no two of its types may name alike.
 */
internal fun CommandContext.familyStatesOf(typeName: String): List<String> = model.family.familyStatesOf(typeName)

/**
 * Why [state] isn't one of the states the Actor type [typeName] can be in ([ActorTypeFamily.statesOf]).
 */
internal fun CommandContext.validateStateOf(typeName: String, state: String): Rejection? {
    val states = model.family.statesOf(typeName)
    return if (state in states) null else SimilarNames.rejection(LookupProblem.STATE_UNKNOWN, LookupProblem.STATE_UNKNOWN_SIMILAR, state, states, typeName, state)
}

/**
 * Why [state] isn't one of the states the Actor type [typeName] declares itself.
 */
internal fun CommandContext.validateStateDeclared(typeName: String, state: String): Rejection? = validateActorType(typeName) ?: requireActorType(typeName).states.let { states ->
    if (state in states) null else SimilarNames.rejection(LookupProblem.STATE_UNKNOWN, LookupProblem.STATE_UNKNOWN_SIMILAR, state, states, typeName, state)
}

/**
 * What keeps the types of the family [root] is the topmost type of from having the states they do, each with the type it is
 * said of: two spelled alike but for capital letters (the same name declared twice is one state, and fine), or one carrying
 * an Actor that Actors start in, which they would start carrying nothing.
 */
internal fun stateProblemsOf(family: ActorTypeFamily, root: String): Sequence<Pair<ActorTypeDefinition, Rejection>> = statesSpelledTwice(family, root) + statesCarryingFirst(family, root)

private fun statesSpelledTwice(family: ActorTypeFamily, root: String) = sequence {
    val spellings = HashMap<String, String>()
    family.familyOf(root).mapNotNull(family::definitionOf).forEach { type ->
        type.states.forEach { state ->
            val spelling = spellings.getOrPut(state.lowercase()) { state }
            if (spelling != state) yield(type to Rejection(CommandProblem.STATE_SPELLED_TWICE, spelling, state))
        }
    }
}

/**
 * Said once of each such state, at the topmost type whose Actors start in it.
 */
private fun statesCarryingFirst(family: ActorTypeFamily, root: String): Sequence<Pair<ActorTypeDefinition, Rejection>> {
    val carrying = family.carriedActorsOf(root).keys
    if (carrying.isEmpty()) return emptySequence()
    return family.familyOf(root).asSequence().mapNotNull(family::definitionOf)
        .mapNotNull { type -> family.statesOf(type.name).firstOrNull()?.takeIf { it in carrying }?.let { type to it } }
        .distinctBy { it.second }
        .map { (type, state) -> type to Rejection(CommandProblem.STATE_CARRYING_FIRST, state, type.name) }
}

/**
 * Why [actorTypes], once the type [typeName] is in its new family, would have two states in one family spelled alike but
 * for capital letters.
 */
internal fun validateFamilyStates(actorTypes: List<ActorTypeDefinition>, typeName: String): Rejection? =
    ActorTypeFamily(actorTypes).let { family -> statesSpelledTwice(family, family.rootOf(typeName)).firstOrNull()?.second }

/**
 * Why [actorTypes], as a change to the family of [typeName] leaves them, would have Actors of one of its types start in a
 * state that carries an Actor.
 */
internal fun validateCarryingFirstStates(actorTypes: List<ActorTypeDefinition>, typeName: String): Rejection? =
    ActorTypeFamily(actorTypes).let { family -> statesCarryingFirst(family, family.rootOf(typeName)).firstOrNull()?.second }

/**
 * The Actor types of the project with [changed] in place of those of their names.
 */
internal fun CommandContext.actorTypesWith(changed: List<ActorTypeDefinition>): List<ActorTypeDefinition> =
    changed.associateBy { it.name }.let { byName -> requireBlockTypes.actorTypes.value.map { byName[it.name] ?: it } }

/**
 * Why [after], Actor types as a change would leave them (with the same Events, of which only states may change), would take
 * away from an Event of [typeName]'s family the Actor it reaches as the one its state carries, or hand it one that isn't of
 * that type or one inheriting from it, or leave one of its Blocks where it can't be: only what the change breaks, never what
 * was wrong already.
 */
internal fun CommandContext.validateCarryingKept(after: List<ActorTypeDefinition>, typeName: String): Rejection? {
    val changed = after.associateBy { it.name }
    val projectAfter = model.withTypes(model.types.map { changed[it.name] ?: it })
    val familyAfter = projectAfter.family
    val actorTypeNames = requireBlockTypes.actorTypes.value.map { it.name }
    val family = model.family
    return family.familyOf(family.rootOf(typeName)).firstNotNullOfOrNull { name ->
        val before = requireActorType(name)
        val definitionAfter = changed[name] ?: before
        val scopeBefore = scopeOf(before)
        val scopeAfter = scopeOf(definitionAfter, projectAfter)
        before.events.indices.firstNotNullOfOrNull { index ->
            val event = before.events[index]
            val eventAfter = definitionAfter.events.getOrNull(index) ?: return@firstNotNullOfOrNull null
            val carried = scopeBefore.carriedBy(event)
            val carriedAfter = scopeAfter.carriedBy(eventAfter)?.actorType
            val standsIn = carriedAfter != null && (carriedAfter == carried?.actorType || carried?.actorType in familyAfter.ancestorsOf(carriedAfter))
            if (carried != null && !standsIn && event.reachesItsOther(actorTypeNames, scopeBefore.forEvent(event))) {
                Rejection(CommandProblem.CARRIED_ACTOR_USED, carried.state, name, carried.name, carried.actorType)
            } else {
                validateEvent(eventAfter, scopeAfter).takeIf { validateEvent(event, scopeBefore) == null }
            }
        }
    }
}
