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
import com.pandulapeter.kubrikoCreator.commands.Rejection

/**
 * Why [value] can't sense here: a Manager type has no position to measure from, one member of the cast isn't counted, and the other Actor has to be there for the
 * distance or direction to it.
 */
internal fun validateSensing(value: NumberValue.Sensing, scope: BlockScope): Rejection? = when {
    scope.kind == BlockTypeKind.MANAGER -> Rejection(PlacementProblem.SENSING_IN_MANAGER_TYPE)
    value is NumberValue.ActorsWithin && value.actorType.isNotEmpty() && value.actorType !in scope.actorTypeNames && scope.actorTypeOf(value.actorType) != null -> Rejection(PlacementProblem.CAST_MEMBER_NOT_COUNTED, value.actorType)
    value.sensedType == null && scope.otherActor == null -> Rejection(PlacementProblem.SENSING_OTHER_WITHOUT_OTHER)
    else -> null
}
