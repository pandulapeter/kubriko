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
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.NumberLimits
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyReference
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.value_item_position

/**
 * Which item of which list Property a value reads, counting from 0.
 */
@Composable
internal fun ListItemFields(
    list: PropertyReference,
    position: NumberValue,
    scope: BlockScope,
    offersRandom: Boolean,
    offersResults: Boolean,
    onListChange: (PropertyReference) -> Unit,
    onPositionChange: (NumberValue) -> Unit,
) {
    PropertyChoice(list, scope, onListChange)
    NumberValueField(
        label = Res.string.value_item_position,
        value = position,
        scope = scope,
        onValueChange = onPositionChange,
        isWhole = true,
        offersRandom = offersRandom,
        offersResults = offersResults,
        limits = NumberLimits.NON_NEGATIVE,
    )
}
