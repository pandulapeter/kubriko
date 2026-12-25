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
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.myBlocks.RemoveFromMyBlocks
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_remove_from_my_blocks
import kubriko.creator.generated.resources.ic_delete
import kubriko.creator.generated.resources.my_blocks_called_by
import org.jetbrains.compose.resources.stringResource

/**
 * What the palette's entry of the user's own Block called [name] offers besides being used.
 */
@Composable
internal fun myBlockActions(name: String): List<ContextAction> {
    val access = LocalMyBlocks.current ?: return emptyList()
    val caller = access.library.callersOf(name).firstOrNull()
    return listOf(
        ContextAction(
            label = stringResource(Res.string.action_remove_from_my_blocks),
            icon = Res.drawable.ic_delete,
            isDestructive = true,
            description = caller?.let { stringResource(Res.string.my_blocks_called_by, it.name) },
            isEnabled = caller == null,
            onClick = { access.change(Invocation(RemoveFromMyBlocks, RemoveFromMyBlocks.Input(name))) },
        ),
    )
}
