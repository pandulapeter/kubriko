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

import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection

/**
 * Why [event] can't be a routine of the type [typeName] whose [others] Events it joins: a state has one routine, which a
 * child's replaces as a whole, so a second one of the same type would never run.
 */
internal fun validateOneRoutinePerState(event: EventDefinition, others: List<EventDefinition>, typeName: String): Rejection? {
    val state = event.state?.takeIf { event.type.isRoutine } ?: return null
    return Rejection(CommandProblem.ROUTINE_TAKEN, state, typeName).takeIf { others.any { it.type.isRoutine && it.state == state } }
}

/**
 * The first of [states] that none of [events] is the routine of, for a new routine, or the first state if each has one.
 */
internal fun stateWithoutRoutine(states: List<String>, events: List<EventDefinition>): String? =
    states.firstOrNull { state -> events.none { it.type.isRoutine && it.state == state } } ?: states.firstOrNull()
