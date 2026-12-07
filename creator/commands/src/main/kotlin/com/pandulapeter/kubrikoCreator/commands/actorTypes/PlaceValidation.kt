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
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.placeValues
import com.pandulapeter.kubrikoCreator.commands.Rejection

/**
 * Why a place [block] takes, a moving Block's or a call's, isn't there in [scope]: the other Actor where there is none, or
 * where the Actor started, the nearest Actor of a type, or a Marker in a Manager type, which isn't in a Scene.
 */
internal fun validatePlaces(block: BlockDefinition, scope: BlockScope): Rejection? {
    val places = block.placeValues
    return when {
        scope.otherActor == null && PlaceValue.Other in places -> Rejection(PlacementProblem.PLACE_OTHER_WITHOUT_OTHER)
        scope.kind != BlockTypeKind.ACTOR && places.any { it == PlaceValue.Start || it is PlaceValue.Nearest || it is PlaceValue.Marker } -> Rejection(PlacementProblem.PLACE_IN_MANAGER_TYPE)
        else -> null
    }
}
