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
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.actorTypes.PutBlocksBack
import com.pandulapeter.kubrikoCreator.commands.actorTypes.TurnIntoBlock

/**
 * What the project says of turning Blocks into a custom Block, and of putting them back, before it is done.
 *
 * @param ownersFor The types whose custom Block those of a type can become, nearest first, or none.
 * @param preview Why it can't be done, or what comes of it.
 * @param placesOf How many calls Blocks put back everywhere would take the place of, or none if they can't be.
 */
internal class BlockTurning(
    val ownersFor: (typeName: String) -> List<String>,
    val preview: (TurnIntoBlock.Input) -> TurnIntoBlock.Preview,
    val placesOf: (PutBlocksBack.Input) -> Int,
)

/**
 * The [BlockTurning] of the open project, or null outside one, where Blocks stay as they are.
 */
internal val LocalBlockTurning = staticCompositionLocalOf<BlockTurning?> { null }

@Composable
internal fun rememberBlockTurning(context: CommandContext): BlockTurning = remember(context) {
    BlockTurning(
        ownersFor = { TurnIntoBlock.ownersFor(context, it) },
        preview = { TurnIntoBlock.preview(context, it) },
        placesOf = { PutBlocksBack.placeCount(context, it) },
    )
}
