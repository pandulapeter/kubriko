/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import com.pandulapeter.kubrikoCreator.ui.components.MenuButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.place_marker
import kubriko.creator.generated.resources.place_nearest
import kubriko.creator.generated.resources.place_point
import kubriko.creator.generated.resources.place_start
import org.jetbrains.compose.resources.stringResource

/**
 * A place a Block takes ([PlaceValue]): which kind it is, then what that kind needs, a point's numbers, the Actor type
 * whose nearest Actor it is, or a Marker's name. Its children go straight into the caller's row.
 */
@Composable
internal fun PlaceValueField(
    value: PlaceValue,
    scope: BlockScope,
    onValueChange: (PlaceValue) -> Unit,
) {
    val isMissing = isPlaceMissing(value, scope)
    MenuButton(
        label = placeText(value, scope).let { if (isMissing) missingChoiceLabel(it) else it },
        options = placesOffered(scope, value),
        optionText = { placeText(it, scope) },
        onSelected = { if (it::class != value::class) onValueChange(it) },
    )
    when (value) {
        is PlaceValue.Point -> OffsetParameters(value.x, value.y, scope, isVelocity = false) { x, y -> onValueChange(value.copy(x = x, y = y)) }
        is PlaceValue.Nearest -> ActorTypeChoice(value.actorType, scope.actorTypeNames) { onValueChange(value.copy(actorType = it)) }
        is PlaceValue.Marker -> TextValueField(value.name, scope, fieldWidth = 140.dp) { onValueChange(value.copy(name = it)) }
        PlaceValue.Start, PlaceValue.Other -> Unit
    }
}

/**
 * Whether [value] isn't there in [scope]: the other Actor where there is none, or a place only an Actor type has in a
 * Manager type.
 */
internal fun isPlaceMissing(value: PlaceValue, scope: BlockScope) = when (value) {
    is PlaceValue.Point -> false
    PlaceValue.Other -> scope.otherActor == null
    PlaceValue.Start, is PlaceValue.Nearest, is PlaceValue.Marker -> scope.kind != BlockTypeKind.ACTOR
}

/**
 * The kinds of place a field in [scope] offers, each as a new one: the other Actor only where there is one, and where the
 * Actor started, the nearest Actor of a type, and a Marker only in an Actor type, though [current] stays offered, so a misplaced choice
 * still shows as chosen.
 */
internal fun placesOffered(scope: BlockScope, current: PlaceValue): List<PlaceValue> {
    val isActor = scope.kind == BlockTypeKind.ACTOR
    return listOfNotNull(
        PlaceValue.Point(),
        PlaceValue.Start.takeIf { isActor || current == PlaceValue.Start },
        PlaceValue.Other.takeIf { scope.otherActor != null || current == PlaceValue.Other },
        PlaceValue.Nearest().takeIf { isActor || current is PlaceValue.Nearest },
        PlaceValue.Marker().takeIf { isActor || current is PlaceValue.Marker },
    )
}

@Composable
private fun placeText(value: PlaceValue, scope: BlockScope) = when (value) {
    is PlaceValue.Point -> stringResource(Res.string.place_point)
    PlaceValue.Start -> stringResource(Res.string.place_start)
    PlaceValue.Other -> otherActorText(scope)
    is PlaceValue.Nearest -> stringResource(Res.string.place_nearest)
    is PlaceValue.Marker -> stringResource(Res.string.place_marker)
}
