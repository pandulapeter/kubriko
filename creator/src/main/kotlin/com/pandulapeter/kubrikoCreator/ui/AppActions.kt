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

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import com.pandulapeter.kubrikoCreator.ui.components.OpenDialogs

/**
 * What each [AppAction] does now, which the menus and the shortcuts run: the window's own (the projects and the settings),
 * and the open workspace's. One that can't be done now has nothing here, which disables its menu entry and its shortcut,
 * and so does every one while a dialog ([openDialogs]) is open, since the menu bar is reached past it. Used on the main
 * thread.
 *
 * @param hasSystemMenuBar Whether the system's menu bar holds the menus, taking the shortcuts that are its accelerators
 *   ([AppAction.isMenuAccelerator]), which [onKey] then leaves to it.
 */
@Stable
internal class AppActions(
    val openDialogs: OpenDialogs = OpenDialogs(),
    val hasSystemMenuBar: Boolean = isRunningOnMacOs,
) {
    /**
     * What the window does on the screen shown.
     */
    var ofWindow: Map<AppAction, () -> Unit> by mutableStateOf(emptyMap())
    private var ofWorkspace: Map<AppAction, () -> Unit> by mutableStateOf(emptyMap())
    private var workspace: Any? = null

    /**
     * What [action] does now, or null when it can't be done.
     */
    operator fun get(action: AppAction): (() -> Unit)? = if (openDialogs.isAnyOpen) null else ofWorkspace[action] ?: ofWindow[action]

    /**
     * Takes [actions] as what the open [workspace] does now, in place of what it, or the workspace before it, did.
     */
    fun setOfWorkspace(workspace: Any, actions: Map<AppAction, () -> Unit>) {
        this.workspace = workspace
        ofWorkspace = actions
    }

    /**
     * Forgets what [workspace] does as it leaves the screen, unless another one already took its place.
     */
    fun clearWorkspace(workspace: Any) {
        if (this.workspace == workspace) clear()
    }

    /**
     * Forgets the workspace's actions and the dialogs, for a window whose content is thrown away without being disposed
     * in order and then built again.
     */
    fun reset() {
        clear()
        openDialogs.reset()
    }

    private fun clear() {
        workspace = null
        ofWorkspace = emptyMap()
    }

    /**
     * Runs what [event] asks for among the shortcuts that are the menu bar's where there is one; the others stay with the
     * workspace ([searchShortcuts], [toHistoryStep]), which lets a focused text field have them first where it needs them.
     *
     * @return Whether the event was taken.
     */
    fun onKey(event: KeyEvent): Boolean {
        if (hasSystemMenuBar || event.type != KeyEventType.KeyDown) return false
        val action = event.toAppAction()?.takeIf { it.isMenuAccelerator } ?: return false
        val run = get(action) ?: return false
        run()
        return true
    }
}

/**
 * The action this key event asks for, if any ([appActionOf]).
 */
internal fun KeyEvent.toAppAction() = appActionOf(key, isShortcutPressed = isPrimaryModifierPressed, isShiftPressed = isShiftPressed, isAltPressed = isAltPressed)

/**
 * The window's [AppActions], which the workspace adds its own to and its menu button shows.
 */
internal val LocalAppActions = staticCompositionLocalOf { AppActions() }
