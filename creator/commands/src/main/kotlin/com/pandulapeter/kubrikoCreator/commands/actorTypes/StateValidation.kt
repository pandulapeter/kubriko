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
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.NameRole
import com.pandulapeter.kubrikoCreator.actors.NameUse
import com.pandulapeter.kubrikoCreator.actors.NamedKind
import com.pandulapeter.kubrikoCreator.actors.NumberValue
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
 * Why [use] can't check the state of the other Actor here, if it does: there is none of its type, or that type has no such
 * state.
 */
internal fun validateOtherStateCheck(use: NameUse, scope: BlockScope): Rejection? = when {
    use.role != NameRole.CHECKS_STATE -> null
    use.kind == NamedKind.TYPE -> if (use.name in scope.actorTypeNames) validateOtherStateOwner(use.name, scope) else null
    else -> use.owner?.let { actorType ->
        val states = scope.actorTypeOf(actorType)?.let { scope.family?.statesOf(it) }.orEmpty()
        if (scope.actorTypeOf(actorType) == null || use.name in states) null else SimilarNames.rejection(LookupProblem.STATE_UNKNOWN, LookupProblem.STATE_UNKNOWN_SIMILAR, use.name, states, actorType, use.name)
    }
}

/**
 * Why [value] can't read how long an Actor has been in its state here: a Manager type has no state of its own, and the
 * other Actor has to be one that can be of the type it names.
 */
internal fun validateTimeInState(value: NumberValue.TimeInState, scope: BlockScope): Rejection? = when (val actorType = value.actorType) {
    null -> Rejection(PlacementProblem.TIME_IN_STATE_IN_MANAGER_TYPE).takeIf { scope.kind == BlockTypeKind.MANAGER }
    !in scope.actorTypeNames -> null
    else -> validateOtherStateOwner(actorType, scope)
}

/**
 * Why the state of the other Actor, as one of [actorType], can't be read here: there is no other Actor, or one that is
 * never of the type.
 */
private fun validateOtherStateOwner(actorType: String, scope: BlockScope) = if (scope.canOtherBe(actorType)) {
    null
} else {
    scope.otherActor?.actorType.let { otherType ->
        if (otherType == null) Rejection(PlacementProblem.OTHER_STATE_WITHOUT_OTHER, actorType) else Rejection(PlacementProblem.OTHER_STATE_OF_OTHER_TYPE, actorType, otherType)
    }
}
