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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlocks
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.my_blocks_newer
import kubriko.creator.generated.resources.my_blocks_unreadable
import org.jetbrains.compose.resources.stringResource

/**
 * Which of the user's own Blocks aren't offered, since their files can't be read.
 */
@Composable
internal fun MyBlocksUnreadable(files: List<MyBlocks.Unreadable>) = Column(
    modifier = Modifier.padding(horizontal = 12.dp),
) {
    files.forEach { file ->
        Text(
            modifier = Modifier.padding(vertical = 4.dp),
            text = if (file.isNewer) stringResource(Res.string.my_blocks_newer, file.name) else stringResource(Res.string.my_blocks_unreadable, file.name, file.path),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
}
