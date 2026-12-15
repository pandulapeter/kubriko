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
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_rename
import kubriko.creator.generated.resources.ic_edit
import org.jetbrains.compose.resources.stringResource

/**
 * The key that renames whatever is focused, as tooltips and menus write it.
 */
internal const val RENAME_SHORTCUT = "F2"

/**
 * The Rename of a row's menu, which [renamedByShortcut] runs too.
 */
@Composable
internal fun renameAction(onRename: () -> Unit) = ContextAction(stringResource(Res.string.action_rename), Res.drawable.ic_edit, shortcut = RENAME_SHORTCUT, onClick = onRename)

/**
 * Calls [onRename] when [RENAME_SHORTCUT] is pressed while this element, or anything in it, is focused.
 */
internal fun Modifier.renamedByShortcut(onRename: () -> Unit): Modifier = onKeyEvent { event ->
    (event.type == KeyEventType.KeyDown && event.key == Key.F2).also { isRename -> if (isRename) onRename() }
}

/**
 * Runs the [renameAction] of a row's [actions], if it offers one, when [RENAME_SHORTCUT] is pressed in the row.
 */
internal fun Modifier.renamedByShortcut(actions: List<ContextAction>): Modifier =
    actions.firstOrNull { it.shortcut == RENAME_SHORTCUT }?.let { renamedByShortcut(it.onClick) } ?: this
