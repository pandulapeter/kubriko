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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_copy
import kubriko.creator.generated.resources.action_cut
import kubriko.creator.generated.resources.action_duplicate
import kubriko.creator.generated.resources.action_move_down
import kubriko.creator.generated.resources.action_move_up
import kubriko.creator.generated.resources.action_paste
import kubriko.creator.generated.resources.action_remove
import kubriko.creator.generated.resources.action_select_all
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What the keys do in the editor's lists, each with its one shortcut: the only table of them, which the lists' key
 * handlers and their menus both read. None is an [AppAction]'s, which works everywhere.
 *
 * @param otherKey A second key doing the same, for keyboards on which the shortcut's own is out of reach.
 */
internal enum class ListShortcut(
    val label: StringResource,
    val shortcut: AppShortcut,
    private val otherKey: Key? = null,
) {
    COPY(Res.string.action_copy, AppShortcut(Key.C, "C")),
    CUT(Res.string.action_cut, AppShortcut(Key.X, "X")),
    PASTE(Res.string.action_paste, AppShortcut(Key.V, "V")),
    DUPLICATE(Res.string.action_duplicate, AppShortcut(Key.D, "D")),
    SELECT_ALL(Res.string.action_select_all, AppShortcut(Key.A, "A")),
    MOVE_UP(Res.string.action_move_up, AppShortcut(Key.DirectionUp, "↑", isPrimary = false, isAlt = true)),
    MOVE_DOWN(Res.string.action_move_down, AppShortcut(Key.DirectionDown, "↓", isPrimary = false, isAlt = true)),
    REMOVE(Res.string.action_remove, AppShortcut(Key.Delete, "Del", isPrimary = false), otherKey = Key.Backspace),
    ;

    /**
     * The menu entry doing what the shortcut does, with its keys written at its end.
     */
    @Composable
    fun action(
        icon: DrawableResource? = null,
        label: StringResource = this.label,
        description: String? = null,
        isEnabled: Boolean = true,
        isDestructive: Boolean = false,
        isSeparated: Boolean = false,
        onClick: () -> Unit,
    ) = ContextAction(
        label = stringResource(label),
        icon = icon,
        isDestructive = isDestructive,
        description = description,
        isSeparated = isSeparated,
        isEnabled = isEnabled,
        shortcut = shortcut.label(),
        onClick = onClick,
    )

    companion object {

        /**
         * What [event] asks for, if anything.
         */
        fun of(event: KeyEvent): ListShortcut? = when {
            event.type != KeyEventType.KeyDown -> null
            // The other one of Cmd and Ctrl makes it another shortcut, which is the system's.
            !event.isPrimaryModifierPressed && (event.isCtrlPressed || event.isMetaPressed) -> null
            else -> of(event.key, isPrimaryPressed = event.isPrimaryModifierPressed, isShiftPressed = event.isShiftPressed, isAltPressed = event.isAltPressed)
        }

        /**
         * What [key] pressed with these asks for, if anything.
         */
        fun of(key: Key, isPrimaryPressed: Boolean, isShiftPressed: Boolean, isAltPressed: Boolean): ListShortcut? = entries.firstOrNull {
            (it.shortcut.key == key || it.otherKey == key) && it.shortcut.isPrimary == isPrimaryPressed && it.shortcut.isShift == isShiftPressed && it.shortcut.isAlt == isAltPressed
        }
    }
}

/**
 * Whether this key event asks for the menu of what the keys are at: Shift+F10, or the menu key.
 */
internal val KeyEvent.isMenuKey get() = type == KeyEventType.KeyDown && (key == CONTEXT_MENU_KEY || (key == Key.F10 && isShiftPressed))

/**
 * The key beside the right Ctrl that opens the menu of what is focused, which Compose has no name for.
 */
private val CONTEXT_MENU_KEY = Key(java.awt.event.KeyEvent.VK_CONTEXT_MENU)
