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
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.RoutineBlock
import com.pandulapeter.kubrikoCreator.actors.withRoutine
import com.pandulapeter.kubrikoCreator.ui.components.LabeledSwitch
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_parameter_restarts
import org.jetbrains.compose.resources.stringResource

/**
 * The routine a Start or Stop routine Block names, and whether Start begins a running one again.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun RoutineBlockParameters(
    block: RoutineBlock,
    scope: BlockScope,
    onBlockChange: (RoutineBlock) -> Unit,
) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    RoutineChoice(block.routine, scope.routineNames, { onBlockChange(block.withRoutine(it)) })
    if (block is RoutineBlock.StartRoutine) {
        LabeledSwitch(
            label = stringResource(Res.string.block_parameter_restarts),
            checked = block.restarts,
            onCheckedChange = { onBlockChange(block.copy(restarts = it)) },
        )
    }
}
