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

import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.ui.components.LocalProjectBoundKeys

/**
 * Whether this key event asks to undo (true), to redo (false), or for neither (null).
 */
internal fun KeyEvent.toHistoryStep() = if (type == KeyEventType.KeyDown) historyStep(key, isShortcutPressed = isPrimaryModifierPressed, isShiftPressed = isShiftPressed) else null

/**
 * [AppAction.UNDO]'s shortcut undoes, and [AppAction.REDO]'s redoes, as Cmd/Ctrl+Y does too, the habit from Windows.
 */
internal fun historyStep(key: Key, isShortcutPressed: Boolean, isShiftPressed: Boolean) = when (appActionOf(key, isShortcutPressed, isShiftPressed, isAltPressed = false)) {
    AppAction.UNDO -> true
    AppAction.REDO -> false
    else -> if (key == Key.Y && isShortcutPressed && !isShiftPressed) false else null
}

/**
 * Makes the element hold the focus when the screen opens, whenever empty space in it is clicked, and when what was focused
 * in it goes (as a field does whose Block is undone from it), so that the undo and redo shortcuts reach it even when
 * nothing inside it is focused.
 */
@Composable
internal fun Modifier.historyShortcutTarget(): Modifier {
    val focusRequester = remember { FocusRequester() }
    var hasFocus by remember { mutableStateOf(false) }
    LaunchedEffect(focusRequester, hasFocus) { if (!hasFocus) focusRequester.requestFocus() }
    return onFocusChanged { hasFocus = it.hasFocus }
        .focusRequester(focusRequester)
        .focusable()
        .pointerInput(focusRequester) { detectTapGestures { focusRequester.requestFocus() } }
}

/**
 * Takes the undo and redo shortcuts, returning whether a key event was one of them: the workspace's own, which it gives
 * to whatever is shown in it.
 */
internal val LocalHistoryKeys = staticCompositionLocalOf<(KeyEvent) -> Boolean> { { false } }

/**
 * The [LocalHistoryKeys] of a workspace: [editorHistory]'s own steps first, then those of its [commands].
 */
@Composable
internal fun rememberHistoryKeys(editorHistory: EditorHistory, commands: CommandExecutor): (KeyEvent) -> Boolean = remember(editorHistory, commands) {
    { event -> event.toHistoryStep()?.let { isUndo -> editorHistory.step(isUndo, commands) } != null }
}

/**
 * Shows [content], an editor in which every edit of a value field is a command as it is typed: the undo and redo
 * shortcuts step the project's history from such a field too, rather than undo its text, which would be one more command.
 */
@Composable
internal fun ProjectBoundFields(content: @Composable () -> Unit) = CompositionLocalProvider(LocalProjectBoundKeys provides LocalHistoryKeys.current, content = content)
