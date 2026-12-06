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
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NumberLimits
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_minimum_time
import kubriko.creator.generated.resources.block_parameter_seconds

/**
 * The state a Switch to Block switches to and, as a rule of a Decide the state Event, how long the rules keep it there.
 */
@Composable
internal fun SwitchStateParameters(
    block: BlockDefinition.SwitchState,
    scope: BlockScope,
    onBlockChange: (BlockDefinition) -> Unit,
): Unit = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    StateChoice(block.state, scope.stateNames, { onBlockChange(block.copy(state = it)) })
    if (scope.eventType == EventType.DECIDE_STATE) {
        UnitText(Res.string.block_minimum_time)
        NumberValueField(
            label = Res.string.block_parameter_seconds,
            value = block.minimumSeconds ?: NumberValue.Fixed(0f),
            scope = scope,
            onValueChange = { onBlockChange(block.copy(minimumSeconds = it.takeUnless { value -> (value as? NumberValue.Fixed)?.value == 0f })) },
            offersEdges = false,
            limits = NumberLimits.NON_NEGATIVE,
        )
    }
}
