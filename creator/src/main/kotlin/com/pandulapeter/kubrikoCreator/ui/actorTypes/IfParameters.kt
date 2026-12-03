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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.NumberLimits
import com.pandulapeter.kubrikoCreator.actors.checkCadenceOf
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_checked_every
import kubriko.creator.generated.resources.block_parameter_seconds

/**
 * What an if Block checks and, where it doesn't on every frame, how often.
 */
@Composable
internal fun IfParameters(
    block: BlockDefinition.If,
    scope: BlockScope,
    onBlockChange: (BlockDefinition) -> Unit,
): Unit = Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    ConditionParameters(block.condition, scope) { onBlockChange(block.copy(condition = it)) }
    scope.checkCadenceOf(block)?.let { cadence ->
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            UnitText(Res.string.block_checked_every)
            NumberValueField(
                label = Res.string.block_parameter_seconds,
                value = cadence,
                scope = scope,
                onValueChange = { onBlockChange(block.copy(checkedEvery = it)) },
                offersEdges = false,
                limits = NumberLimits.NON_NEGATIVE,
            )
        }
    }
}
