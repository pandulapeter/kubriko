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

import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.readsEdges
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection

/**
 * Why [value] can't sense here: a Manager type has no position to measure from, the other Actor has to be there for the
 * distance or direction to it, and a distance is no edge.
 */
internal fun validateSensing(value: NumberValue.Sensing, scope: BlockScope): Rejection? = when {
    scope.kind == BlockTypeKind.MANAGER -> Rejection(PlacementProblem.SENSING_IN_MANAGER_TYPE)
    value.sensedType == null && scope.otherActor == null -> Rejection(PlacementProblem.SENSING_OTHER_WITHOUT_OTHER)
    value is NumberValue.ActorsWithin && value.distance.readsEdges -> Rejection(CommandProblem.NUMBER_EDGE_NOT_TAKEN)
    else -> null
}
