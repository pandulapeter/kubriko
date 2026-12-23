/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition

/**
 * The places a change of [shown] is about, which the command names by their indices, as the user saw them when asking for
 * it. Checked once the change's turn has come ([Invocation.validate]), since a change made meanwhile may have moved
 * something else to those places.
 *
 * What was only edited where it stood is still what the user meant: typing sends a change for every letter, and each of
 * those waiting for its turn was asked for before the ones ahead of it showed.
 *
 * @param events The indices of the Events it is about.
 * @param blocks The indices of the Blocks it is about, by the index of their Event.
 * @param texts The indices of the texts of a Manager type it is about.
 * @param states The indices of the states of an Actor type it is about.
 */
public data class ExpectedPlaces(
    val shown: BlockTypeDefinition,
    val events: Set<Int> = emptySet(),
    val blocks: Map<Int, Set<Int>> = emptyMap(),
    val texts: Set<Int> = emptySet(),
    val states: Set<Int> = emptySet(),
) {
    /**
     * Refuses the change if something else is at one of the places now. A type that is gone is left for the command to refuse.
     */
    internal fun validate(context: CommandContext): Rejection? {
        val current = context.blockTypes?.get(shown.name) ?: return null
        val isHeld = areEventsHeld(current.events) &&
            blocks.all { (event, places) ->
                areHeld(places, shown.events.getOrNull(event)?.blocks.orEmpty(), current.events.getOrNull(event)?.blocks.orEmpty()) { one, other -> one::class == other::class }
            } &&
            areHeld(texts, shown.shownTexts, current.shownTexts) { _, _ -> true } &&
            areHeld(states, shown.ownStates, current.ownStates) { _, _ -> true }
        return if (isHeld) null else Rejection(CommandProblem.CHANGED_MEANWHILE, shown.name)
    }

    private val BlockTypeDefinition.shownTexts get() = (this as? ManagerTypeDefinition)?.texts.orEmpty()

    private val BlockTypeDefinition.ownStates get() = (this as? ActorTypeDefinition)?.states.orEmpty()

    private fun <T> areHeld(places: Set<Int>, shown: List<T>, current: List<T>, isSameKind: (T, T) -> Boolean) =
        places.all { it in current.indices && current[it] == shown.getOrNull(it) } || isOnlyEdited(shown, current, isSameKind)

    /**
     * An Event is told by what makes it happen, or by everything in it where the type has another number of such Events now.
     */
    private fun areEventsHeld(current: List<EventDefinition>): Boolean {
        val shownTriggers = shown.events.map { it.trigger }
        val triggers = current.map { it.trigger }
        fun isHeld(place: Int): Boolean {
            val trigger = shownTriggers.getOrNull(place) ?: return false
            return triggers.getOrNull(place) == trigger && (triggers.count { it == trigger } == shownTriggers.count { it == trigger } || current[place] == shown.events[place])
        }
        return events.all(::isHeld) || isOnlyEdited(shownTriggers, triggers) { one, other -> one.type == other.type }
    }

    /**
     * Whether everything in [shown] is where it was in [current], which may have more after it: what isn't the same is of the
     * same kind and wasn't somewhere else before, so it was edited, and nothing shown moved on to the end.
     */
    private fun <T> isOnlyEdited(shown: List<T>, current: List<T>, isSameKind: (T, T) -> Boolean) = shown.size <= current.size &&
        shown.indices.all { current[it] == shown[it] || (isSameKind(shown[it], current[it]) && current[it] !in shown) } &&
        current.drop(shown.size).none { it in shown }
}
