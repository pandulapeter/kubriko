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
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_duplicate_block
import kubriko.creator.generated.resources.action_move_down
import kubriko.creator.generated.resources.action_move_up
import kubriko.creator.generated.resources.action_remove
import kubriko.creator.generated.resources.ic_close
import kubriko.creator.generated.resources.ic_copy
import kubriko.creator.generated.resources.ic_move_down
import kubriko.creator.generated.resources.ic_move_up
import org.jetbrains.compose.resources.stringResource

/**
 * What the menu of the Block at [index] of an Event's [count] offers. Moving is the single-Block move a drag makes, to the
 * [onMove] gap; an else or end Block ([role]) has no Duplicate, since its copy would mark no section.
 */
@Composable
internal fun blockRowActions(
    index: Int,
    count: Int,
    role: BlockNesting.Role,
    onMove: (gap: Int) -> Unit,
    onDuplicate: () -> Unit,
    onRemove: () -> Unit,
): List<ContextAction> = listOfNotNull(
    ContextAction(stringResource(Res.string.action_move_up), Res.drawable.ic_move_up, isEnabled = index > 0) { onMove(index - 1) },
    ContextAction(stringResource(Res.string.action_move_down), Res.drawable.ic_move_down, isEnabled = index < count - 1) { onMove(index + 2) },
    ContextAction(stringResource(Res.string.action_duplicate_block), Res.drawable.ic_copy, onClick = onDuplicate).takeIf { role == BlockNesting.Role.PLAIN || role == BlockNesting.Role.OPENS },
    ContextAction(stringResource(Res.string.action_remove), Res.drawable.ic_close, isDestructive = true, isSeparated = true, onClick = onRemove),
)
