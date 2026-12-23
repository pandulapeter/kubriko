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

import androidx.compose.material3.Switch
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.NumberRole
import com.pandulapeter.kubrikoCreator.actors.ToggleValue
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_parameter_value

/**
 * What a Result Block ends its custom Block with: a number, a text, or on or off, as the custom Block's result is.
 */
@Composable
internal fun ResultBlockParameters(
    block: BlockDefinition,
    scope: BlockScope,
    onBlockChange: (BlockDefinition) -> Unit,
) = when (block) {
    is BlockDefinition.ResultNumber -> NumberValueField(Res.string.block_parameter_value, block.value, scope, NumberRole.VALUE, { onBlockChange(block.copy(value = it)) })
    is BlockDefinition.ResultText -> TextValueField(block.value, scope, fieldWidth = 180.dp) { onBlockChange(block.copy(value = it)) }
    is BlockDefinition.ResultToggle -> ToggleValueField(block.value, scope, onValueChange = { onBlockChange(block.copy(value = it)) }) { isOn ->
        Switch(checked = isOn, onCheckedChange = { onBlockChange(block.copy(value = ToggleValue.Fixed(it))) })
    }
    else -> throw IllegalArgumentException("$block is no Result Block.")
}
