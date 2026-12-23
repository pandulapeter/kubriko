/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context.rules

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CarriedActor
import com.pandulapeter.kubrikoCreator.actors.StateNaming
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames
import com.pandulapeter.kubrikoCreator.commands.actorTypes.missingActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.stateProblemsOf

/**
 * What the states of an Actor type are called, what they carry, and what the types of a family have to agree on about them.
 */
internal object StateRules : ProjectRule {
    override fun brokenIn(project: RuleProject): Sequence<Broken> =
        project.actorTypes.asSequence().flatMap { type -> stateNames(project, type) + carriedActors(project, type) } +
            project.familyRoots.asSequence().flatMap { root -> stateProblemsOf(project.model.family, root).mapNotNull { (type, rejection) -> project.broken(type, " states", rejection) } }

    /**
     * Those differing in capital letters alone are said of the family, so only a name repeated exactly is said here.
     */
    private fun stateNames(project: RuleProject, type: ActorTypeDefinition) = type.states.mapIndexedNotNull { index, state ->
        project.broken(type, " states[$index]", StateNaming.validate(state, type.states.take(index).filter { it == state })?.let(::Rejection))
    }

    private fun carriedActors(project: RuleProject, type: ActorTypeDefinition) = type.carriedActors.mapIndexedNotNull { index, carried ->
        project.broken(type, " carriedActors[$index]", validateCarried(project, type, carried))
    }

    private fun validateCarried(project: RuleProject, type: ActorTypeDefinition, carried: CarriedActor): Rejection? {
        val states = project.model.family.familyStatesOf(type.name)
        val actorTypeNames = project.model.actorTypes.map { it.name }
        return StateNaming.validateCarriedName(carried.name)?.let(::Rejection) ?: when {
            carried.state !in states -> SimilarNames.rejection(LookupProblem.STATE_UNKNOWN, LookupProblem.STATE_UNKNOWN_SIMILAR, carried.state, states, type.name, carried.state)
            carried.actorType !in actorTypeNames -> missingActorType(carried.actorType, actorTypeNames, project.model.types.map { it.name } - actorTypeNames.toSet())
            else -> null
        }
    }
}
