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

import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition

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
 */
public data class ExpectedPlaces(
    val shown: BlockTypeDefinition,
    val events: Set<Int>,
    val blocks: Map<Int, Set<Int>> = emptyMap(),
) {
    /**
     * Refuses the change if something else is at one of the places now. A type that is gone is left for the command to refuse.
     */
    internal fun validate(context: CommandContext): Rejection? {
        val current = context.blockTypes?.get(shown.name)?.events ?: return null
        val isHeld = areEventsHeld(current) && blocks.all { (event, places) ->
            val shownBlocks = shown.events.getOrNull(event)?.blocks.orEmpty()
            val currentBlocks = current.getOrNull(event)?.blocks.orEmpty()
            places.all { it in currentBlocks.indices && currentBlocks[it] == shownBlocks.getOrNull(it) } ||
                isOnlyEdited(shownBlocks, currentBlocks) { one, other -> one::class == other::class }
        }
        return if (isHeld) null else Rejection(CommandProblem.CHANGED_MEANWHILE, shown.name)
    }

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
