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
import com.pandulapeter.kubrikoCreator.actors.NumberLimits
import com.pandulapeter.kubrikoCreator.ui.components.LabeledSwitch
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_parameter_looping
import kubriko.creator.generated.resources.block_parameter_volume
import org.jetbrains.compose.resources.stringResource

/**
 * What a Block playing a sound or music plays, and how loud.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AudioBlockParameters(
    block: BlockDefinition,
    scope: BlockScope,
    onBlockChange: (BlockDefinition) -> Unit,
) = when (block) {
    is BlockDefinition.PlaySound -> FlowRow(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    SoundValueField(block.sound, scope) { onBlockChange(block.copy(sound = it)) }
    PercentField(Res.string.block_parameter_volume, block.volume, scope, { onBlockChange(block.copy(volume = it)) }, limits = NumberLimits.VOLUME)
}
is BlockDefinition.PlayMusic -> FlowRow(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    MusicValueField(block.music, scope) { onBlockChange(block.copy(music = it)) }
    LabeledSwitch(
        label = stringResource(Res.string.block_parameter_looping),
        checked = block.isLooping,
        onCheckedChange = { onBlockChange(block.copy(isLooping = it)) },
    )
    PercentField(Res.string.block_parameter_volume, block.volume, scope, { onBlockChange(block.copy(volume = it)) }, limits = NumberLimits.VOLUME)
}
    else -> throw IllegalArgumentException("$block plays nothing.")
}
