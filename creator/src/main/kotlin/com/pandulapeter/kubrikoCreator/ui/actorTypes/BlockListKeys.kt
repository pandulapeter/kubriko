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

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import com.pandulapeter.kubrikoCreator.ui.ListShortcut
import com.pandulapeter.kubrikoCreator.ui.isMenuKey

/**
 * What a key does in the list of an Event's Blocks while the list itself holds the focus.
 */
internal sealed interface BlockListKey {

    data class Move(val by: Int, val isExtending: Boolean) : BlockListKey

    data class Jump(val isToEnd: Boolean, val isExtending: Boolean) : BlockListKey

    data class Act(val shortcut: ListShortcut) : BlockListKey

    data object OpenMenu : BlockListKey

    data object EnterFields : BlockListKey

    /**
     * Writes a line after what is selected, where Blocks read as sentences.
     */
    data object Write : BlockListKey

    data object Leave : BlockListKey

    data object Clear : BlockListKey

    companion object {

        fun of(event: KeyEvent): BlockListKey? = when {
            event.type != KeyEventType.KeyDown -> null
            event.isMenuKey -> OpenMenu
            else -> ListShortcut.of(event)?.let(::Act)
                ?: if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed) null else ofPlain(event.key, isExtending = event.isShiftPressed)
        }

        private fun ofPlain(key: Key, isExtending: Boolean): BlockListKey? = when (key) {
            Key.DirectionUp -> Move(by = -1, isExtending)
            Key.DirectionDown -> Move(by = 1, isExtending)
            Key.DirectionLeft -> Leave.takeIf { !isExtending }
            Key.MoveHome -> Jump(isToEnd = false, isExtending)
            Key.MoveEnd -> Jump(isToEnd = true, isExtending)
            Key.Enter, Key.NumPadEnter -> if (isExtending) Write else EnterFields
            Key.Escape -> Clear.takeIf { !isExtending }
            else -> null
        }
    }
}
