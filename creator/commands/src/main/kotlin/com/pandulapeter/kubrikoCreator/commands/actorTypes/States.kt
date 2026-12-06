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

internal fun CommandContext.actorTypeFamily() = ActorTypeFamily(requireBlockTypes.actorTypes.value)

/**
 * The states of the family of the Actor type [typeName], which no two of its types may name alike.
 */
internal fun CommandContext.familyStatesOf(typeName: String): List<String> = actorTypeFamily().familyStatesOf(typeName)

/**
 * Why [state] isn't one of the states the Actor type [typeName] can be in ([ActorTypeFamily.statesOf]).
 */
internal fun CommandContext.validateStateOf(typeName: String, state: String): Rejection? {
    val states = actorTypeFamily().statesOf(typeName)
    return if (state in states) null else SimilarNames.rejection(LookupProblem.STATE_UNKNOWN, LookupProblem.STATE_UNKNOWN_SIMILAR, state, states, typeName, state)
}

/**
 * Why [state] isn't one of the states the Actor type [typeName] declares itself.
 */
internal fun CommandContext.validateStateDeclared(typeName: String, state: String): Rejection? = validateActorType(typeName) ?: requireActorType(typeName).states.let { states ->
    if (state in states) null else SimilarNames.rejection(LookupProblem.STATE_UNKNOWN, LookupProblem.STATE_UNKNOWN_SIMILAR, state, states, typeName, state)
}

/**
 * Why [actorTypes], once the type [typeName] is in its new family, would have two states in one family spelled alike but
 * for capital letters. The same name declared twice is one state, and fine.
 */
internal fun validateFamilyStates(actorTypes: List<ActorTypeDefinition>, typeName: String): Rejection? {
    val family = ActorTypeFamily(actorTypes)
    val states = family.familyStatesOf(family.rootOf(typeName))
    return states.firstNotNullOfOrNull { state -> states.firstOrNull { it != state && it.equals(state, ignoreCase = true) }?.let { Rejection(CommandProblem.STATE_SPELLED_TWICE, state, it) } }
}

/**
 * Why [actorTypes], as a change to the family of [typeName] leaves them, would have Actors of one of its types start in a
 * state that carries an Actor, which they would start carrying nothing.
 */
internal fun validateCarryingFirstStates(actorTypes: List<ActorTypeDefinition>, typeName: String): Rejection? {
    val family = ActorTypeFamily(actorTypes)
    return family.familyOf(family.rootOf(typeName)).firstNotNullOfOrNull { name ->
        family.statesOf(name).firstOrNull()?.takeIf { it in family.carriedActorsOf(name) }?.let { Rejection(CommandProblem.STATE_CARRYING_FIRST, it, name) }
    }
}

/**
 * The Actor types of the project with [changed] in place of those of their names.
 */
internal fun CommandContext.actorTypesWith(changed: List<ActorTypeDefinition>): List<ActorTypeDefinition> =
    changed.associateBy { it.name }.let { byName -> requireBlockTypes.actorTypes.value.map { byName[it.name] ?: it } }

/**
 * Why [after], Actor types as a change would leave them, would take away from an Event of [typeName]'s family the Actor it
 * reaches as the one its state carries, or hand it one of another type, or leave one of its Blocks where it can't be:
 * only what the change breaks, never what was wrong already.
 */
internal fun CommandContext.validateCarryingKept(after: List<ActorTypeDefinition>, typeName: String): Rejection? {
    val changed = after.associateBy { it.name }
    val typesAfter = requireBlockTypes.types.value.map { changed[it.name] ?: it }
    val actorTypeNames = requireBlockTypes.actorTypes.value.map { it.name }
    val family = actorTypeFamily()
    return family.familyOf(family.rootOf(typeName)).firstNotNullOfOrNull { name ->
        val before = requireActorType(name)
        val definitionAfter = changed[name] ?: before
        val scopeBefore = scopeOf(before)
        val scopeAfter = scopeOf(definitionAfter, typesAfter)
        before.events.indices.firstNotNullOfOrNull { index ->
            val event = before.events[index]
            val eventAfter = definitionAfter.events[index]
            val carried = scopeBefore.carriedBy(event)
            if (carried != null && scopeAfter.carriedBy(eventAfter)?.actorType != carried.actorType && event.reachesItsOther(actorTypeNames, scopeBefore.forEvent(event))) {
                Rejection(CommandProblem.CARRIED_ACTOR_USED, carried.state, name, carried.name, carried.actorType)
            } else {
                validateEvent(eventAfter, scopeAfter).takeIf { validateEvent(event, scopeBefore) == null }
            }
        }
    }
}
