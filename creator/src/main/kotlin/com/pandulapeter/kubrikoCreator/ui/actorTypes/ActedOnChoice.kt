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

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.pandulapeter.kubrikoCreator.actors.ActingBlock
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.acting
import com.pandulapeter.kubrikoCreator.ui.components.MenuButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_on_other
import kubriko.creator.generated.resources.block_on_this
import org.jetbrains.compose.resources.stringResource

/**
 * Which Actor [block] moves or draws: a choice where there is more than one it could be, and only said where it has to be the other.
 */
@Composable
internal fun ActedOnChoice(
    block: ActingBlock,
    scope: BlockScope,
    onBlockChange: (BlockDefinition) -> Unit,
) {
    val options = actedOnOffered(block, scope)
    if (options.size < 2) {
        if (block.onOther) {
            Text(
                text = stringResource(Res.string.block_on_other),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        return
    }
    MenuButton(
        label = stringResource(if (block.onOther) Res.string.block_on_other else Res.string.block_on_this),
        options = options,
        optionText = { stringResource(if (it) Res.string.block_on_other else Res.string.block_on_this) },
        onSelected = { onBlockChange(block.acting(onOther = it)) },
    )
}

/**
 * Whether [block] can act on the other Actor (true) or the one whose Block it is (false) in [scope], which only an Actor type has.
 * What it does now stays offered, so a misplaced choice still shows.
 */
internal fun actedOnOffered(block: ActingBlock, scope: BlockScope): List<Boolean> =
    listOf(false, true).filter { onOther -> onOther == block.onOther || if (onOther) scope.otherActor != null else scope.kind == BlockTypeKind.ACTOR }
