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
import androidx.compose.ui.Modifier
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.needsOther
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_else_stray
import kubriko.creator.generated.resources.block_end_stray
import kubriko.creator.generated.resources.block_other_missing
import org.jetbrains.compose.resources.stringResource

/**
 * What is wrong with where [block] is, each a line of its own with [modifier].
 */
@Composable
internal fun BlockProblems(block: BlockDefinition, nesting: BlockNesting, scope: BlockScope, modifier: Modifier = Modifier) = listOfNotNull(
    (if (block == BlockDefinition.Else) Res.string.block_else_stray else Res.string.block_end_stray).takeIf { nesting.role == BlockNesting.Role.STRAY },
    Res.string.block_other_missing.takeIf { block.needsOther && scope.otherActor == null },
).forEach { problem ->
    Text(
        modifier = modifier,
        text = stringResource(problem),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
    )
}
