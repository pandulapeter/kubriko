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
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.ui.ListShortcut
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_paste
import kubriko.creator.generated.resources.action_paste_after
import kubriko.creator.generated.resources.blocks_none_copied
import kubriko.creator.generated.resources.ic_close
import kubriko.creator.generated.resources.ic_copy
import kubriko.creator.generated.resources.ic_cut
import kubriko.creator.generated.resources.ic_duplicate
import kubriko.creator.generated.resources.ic_move_down
import kubriko.creator.generated.resources.ic_move_up
import kubriko.creator.generated.resources.ic_paste
import kubriko.creator.generated.resources.ic_select
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What the menu of one of an Event's [blocks] offers to do ([onChosen]) with the [run] of them it is for: those selected, or
 * what the Block opens. An else or end Block alone can't be copied, since its copy would mark no section.
 */
@Composable
internal fun blockRowActions(
    blocks: List<BlockDefinition>,
    run: IntRange,
    canPaste: Boolean,
    onChosen: (ListShortcut) -> Unit,
): List<ContextAction> = listOfNotNull(
    if (blocks.canBeCopied(run)) ListShortcut.COPY.action(Res.drawable.ic_copy) { onChosen(ListShortcut.COPY) } else null,
    if (blocks.canBeCopied(run)) ListShortcut.CUT.action(Res.drawable.ic_cut) { onChosen(ListShortcut.CUT) } else null,
    pasteAction(canPaste, label = Res.string.action_paste_after) { onChosen(ListShortcut.PASTE) },
    if (blocks.canBeCopied(run)) ListShortcut.DUPLICATE.action(Res.drawable.ic_duplicate) { onChosen(ListShortcut.DUPLICATE) } else null,
    ListShortcut.SELECT_ALL.action(Res.drawable.ic_select) { onChosen(ListShortcut.SELECT_ALL) },
    ListShortcut.MOVE_UP.action(Res.drawable.ic_move_up, isEnabled = run.first > 0, isSeparated = true) { onChosen(ListShortcut.MOVE_UP) },
    ListShortcut.MOVE_DOWN.action(Res.drawable.ic_move_down, isEnabled = run.last < blocks.lastIndex) { onChosen(ListShortcut.MOVE_DOWN) },
    ListShortcut.REMOVE.action(Res.drawable.ic_close, isDestructive = true, isSeparated = true) { onChosen(ListShortcut.REMOVE) },
)

/**
 * Pastes Blocks, or says why there is nothing to paste.
 */
@Composable
internal fun pasteAction(canPaste: Boolean, label: StringResource = Res.string.action_paste, onClick: () -> Unit) = ListShortcut.PASTE.action(
    icon = Res.drawable.ic_paste,
    label = label,
    description = if (canPaste) null else stringResource(Res.string.blocks_none_copied),
    isEnabled = canPaste,
    onClick = onClick,
)
