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
import androidx.compose.ui.Modifier
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.SavingBlock
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_load_game_note
import kubriko.creator.generated.resources.block_save_game_note

/**
 * What a saved game keeps, under a [block] that saves or loads one, whose title doesn't tell.
 */
@Composable
internal fun SavingNote(block: BlockDefinition, modifier: Modifier = Modifier) {
    when (block) {
        SavingBlock.SaveGame -> QuietNote(Res.string.block_save_game_note, modifier)
        SavingBlock.LoadGame -> QuietNote(Res.string.block_load_game_note, modifier)
        else -> Unit
    }
}
