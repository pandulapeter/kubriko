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
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames

internal fun unknownState(state: String, scope: BlockScope) =
    SimilarNames.rejection(LookupProblem.STATE_UNKNOWN, LookupProblem.STATE_UNKNOWN_SIMILAR, state, scope.stateNames, scope.typeName, state)

/**
 * Why [block] can't switch to its state here: the state carries an Actor, and there is no other one here it can hand it.
 */
internal fun validateCarriedHandedOn(block: BlockDefinition.SwitchState, scope: BlockScope) = scope.carriedActors[block.state]?.takeUnless { scope.canOtherBe(it.actorType) }?.let {
    Rejection(PlacementProblem.BLOCK_SWITCH_STATE_WITHOUT_CARRIED, block.state, it.actorType)
}

/**
 * Why [check] can't check the state of the other Actor here: there is none of its type, or that type has no such state.
 */
internal fun validateOtherStateCheck(check: ConditionDefinition.InState, scope: BlockScope): Rejection? {
    val actorType = check.actorType ?: return null
    val states = scope.family?.statesOf(actorType).orEmpty()
    return when {
        actorType !in scope.actorTypeNames -> null
        !scope.canOtherBe(actorType) -> scope.otherActor?.actorType.let { otherType ->
            if (otherType == null) Rejection(PlacementProblem.OTHER_STATE_WITHOUT_OTHER, actorType) else Rejection(PlacementProblem.OTHER_STATE_OF_OTHER_TYPE, actorType, otherType)
        }
        check.state.isNotEmpty() && check.state !in states ->
            SimilarNames.rejection(LookupProblem.STATE_UNKNOWN, LookupProblem.STATE_UNKNOWN_SIMILAR, check.state, states, actorType, check.state)
        else -> null
    }
}
