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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.NumberLimits
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_parameter_speed
import kubriko.creator.generated.resources.block_velocity_unit

/**
 * Where a Block moving the Actor towards a place goes, and at which speed.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MovingBlockParameters(
    block: MovingBlock,
    scope: BlockScope,
    onBlockChange: (BlockDefinition) -> Unit,
) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    PlaceValueField(block.place, scope) { place ->
        onBlockChange(
            when (block) {
                is MovingBlock.WalkTo -> block.copy(place = place)
            },
        )
    }
    NumberValueField(
        label = Res.string.block_parameter_speed,
        value = block.speed,
        scope = scope,
        onValueChange = { speed ->
            onBlockChange(
                when (block) {
                    is MovingBlock.WalkTo -> block.copy(speed = speed)
                },
            )
        },
        offersEdges = false,
        limits = NumberLimits.NON_NEGATIVE,
    )
    UnitText(Res.string.block_velocity_unit)
}
