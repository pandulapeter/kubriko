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

import androidx.compose.ui.input.key.Key
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ListShortcutTest {

    private fun shortcutOf(key: Key, isPrimary: Boolean = false, isShift: Boolean = false, isAlt: Boolean = false) =
        ListShortcut.of(key, isPrimaryPressed = isPrimary, isShiftPressed = isShift, isAltPressed = isAlt)

    @Test
    fun everyKeyAsksForItsOwnAction() {
        assertEquals(ListShortcut.COPY, shortcutOf(Key.C, isPrimary = true))
        assertEquals(ListShortcut.CUT, shortcutOf(Key.X, isPrimary = true))
        assertEquals(ListShortcut.PASTE, shortcutOf(Key.V, isPrimary = true))
        assertEquals(ListShortcut.DUPLICATE, shortcutOf(Key.D, isPrimary = true))
        assertEquals(ListShortcut.SELECT_ALL, shortcutOf(Key.A, isPrimary = true))
        assertEquals(ListShortcut.MOVE_UP, shortcutOf(Key.DirectionUp, isAlt = true))
        assertEquals(ListShortcut.MOVE_DOWN, shortcutOf(Key.DirectionDown, isAlt = true))
        assertEquals(ListShortcut.REMOVE, shortcutOf(Key.Delete))
        assertEquals(ListShortcut.REMOVE, shortcutOf(Key.Backspace))
    }

    @Test
    fun anotherModifierMakesItAnotherKey() {
        assertNull(shortcutOf(Key.D))
        assertNull(shortcutOf(Key.D, isPrimary = true, isShift = true))
        assertNull(shortcutOf(Key.DirectionUp))
        assertNull(shortcutOf(Key.DirectionUp, isAlt = true, isPrimary = true))
        assertNull(shortcutOf(Key.Backspace, isPrimary = true))
        assertNull(shortcutOf(Key.Delete, isShift = true))
    }

    @Test
    fun noneIsAShortcutOfTheApp() = assertEquals(
        emptySet(),
        ListShortcut.entries.mapTo(HashSet()) { it.shortcut.label(isMacOs = false) } intersect AppAction.entries.mapNotNullTo(HashSet()) { it.shortcut?.label(isMacOs = false) },
    )

    @Test
    fun aShortcutIsWrittenAsTheSystemWritesIts() {
        assertEquals("⌘D", ListShortcut.DUPLICATE.shortcut.label(isMacOs = true))
        assertEquals("Ctrl+D", ListShortcut.DUPLICATE.shortcut.label(isMacOs = false))
        assertEquals("⌥↑", ListShortcut.MOVE_UP.shortcut.label(isMacOs = true))
        assertEquals("Alt+↑", ListShortcut.MOVE_UP.shortcut.label(isMacOs = false))
        assertEquals("Del", ListShortcut.REMOVE.shortcut.label(isMacOs = true))
        assertEquals("Del", ListShortcut.REMOVE.shortcut.label(isMacOs = false))
    }
}
