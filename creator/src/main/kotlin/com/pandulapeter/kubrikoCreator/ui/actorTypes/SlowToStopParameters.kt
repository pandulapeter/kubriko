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
import kubriko.creator.generated.resources.block_slow_to_stop_rate
import kubriko.creator.generated.resources.block_slow_to_stop_unit

/**
 * How fast a Slow to a stop Block slows the Actor down.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SlowToStopParameters(
    block: MovingBlock.SlowToStop,
    scope: BlockScope,
    onBlockChange: (BlockDefinition) -> Unit,
) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    NumberValueField(
        label = Res.string.block_slow_to_stop_rate,
        value = block.speed,
        scope = scope,
        onValueChange = { onBlockChange(block.copy(speed = it)) },
        offersEdges = false,
        limits = NumberLimits.NON_NEGATIVE,
    )
    UnitText(Res.string.block_slow_to_stop_unit)
}
