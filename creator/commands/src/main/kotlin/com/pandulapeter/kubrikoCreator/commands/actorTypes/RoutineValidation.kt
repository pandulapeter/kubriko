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

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.RoutineBlock
import com.pandulapeter.kubrikoCreator.actors.RoutineNaming
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames

/**
 * Why [event] can't be a routine of the type [typeName] whose [others] Events it joins: a state has one routine, and a
 * name names one, which a child's replaces as a whole, so a second one of the same type would never run.
 */
internal fun validateOneRoutinePerState(event: EventDefinition, others: List<EventDefinition>, typeName: String): Rejection? {
    event.trigger.routine?.let { routine ->
        return Rejection(CommandProblem.ROUTINE_NAME_TAKEN, routine, typeName).takeIf { others.any { it.trigger.routine == routine } }
    }
    val state = event.state?.takeIf { event.type == EventType.STATE_ROUTINE } ?: return null
    return Rejection(CommandProblem.ROUTINE_TAKEN, state, typeName).takeIf { others.any { it.type == EventType.STATE_ROUTINE && it.state == state } }
}

/**
 * Why [event] can't name the routine it names: only a routine Event names one, which it has to, by a name it can have.
 */
internal fun validateRoutineName(event: EventDefinition): Rejection? = when {
    event.routine != null && event.type != EventType.ROUTINE -> Rejection(PlacementProblem.ROUTINE_NOT_ALLOWED)
    event.type != EventType.ROUTINE -> null
    else -> event.routine?.let { RoutineNaming.validate(it)?.let(::Rejection) } ?: Rejection(PlacementProblem.ROUTINE_MISSING).takeIf { event.routine == null }
}

/**
 * Why [block] can't start or stop the routine it names in its [scope]: a project custom Block has no routines of its own,
 * and any other names one of its type's family, or none while it is unchosen.
 */
internal fun validateRoutineBlock(block: BlockDefinition, scope: BlockScope): Rejection? = when {
    block !is RoutineBlock -> null
    // A project custom Block's routine would be each calling type's own, which nothing there could tell.
    scope.typeName == ProjectCustomBlocks.TYPE_NAME -> Rejection(CommandProblem.PROJECT_BLOCK_ROUTINE)
    block.routine.isEmpty() || block.routine in scope.routineNames -> null
    else -> SimilarNames.rejection(LookupProblem.ROUTINE_UNKNOWN, LookupProblem.ROUTINE_UNKNOWN_SIMILAR, block.routine, scope.routineNames, scope.typeName, block.routine)
}

/**
 * The first of [states] that none of [events] is the routine of, for a new routine, or the first state if each has one.
 */
internal fun stateWithoutRoutine(states: List<String>, events: List<EventDefinition>): String? =
    states.firstOrNull { state -> events.none { it.type == EventType.STATE_ROUTINE && it.state == state } } ?: states.firstOrNull()
