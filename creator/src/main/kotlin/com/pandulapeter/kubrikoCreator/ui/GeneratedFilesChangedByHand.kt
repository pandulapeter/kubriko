/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypes
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.actorTypes.DiscardGeneratedFileChanges

/**
 * The generated files every project has that were changed by hand ([BlockTypes.supportFilesChangedByHand]), sorted by
 * name, and how to discard one's edits.
 */
internal class GeneratedFilesChangedByHand(
    val names: List<String>,
    val onDiscard: (String) -> Unit,
)

/**
 * The generated files of [blockTypes] changed by hand, whose edits are discarded through [commands].
 */
@Composable
internal fun rememberGeneratedFilesChangedByHand(blockTypes: BlockTypes?, commands: CommandExecutor): GeneratedFilesChangedByHand {
    val names = blockTypes?.supportFilesChangedByHand?.collectAsState()?.value.orEmpty()
    return remember(names, commands) {
        GeneratedFilesChangedByHand(names.sorted()) { name -> commands.dispatch(Invocation(DiscardGeneratedFileChanges, DiscardGeneratedFileChanges.Input(name))) }
    }
}
