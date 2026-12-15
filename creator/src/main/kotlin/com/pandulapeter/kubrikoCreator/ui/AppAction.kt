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
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_close_project
import kubriko.creator.generated.resources.action_find_in_project
import kubriko.creator.generated.resources.action_new_project
import kubriko.creator.generated.resources.action_open_creator_settings
import kubriko.creator.generated.resources.action_open_project
import kubriko.creator.generated.resources.action_play
import kubriko.creator.generated.resources.action_quick_open
import kubriko.creator.generated.resources.action_redo
import kubriko.creator.generated.resources.action_stop
import kubriko.creator.generated.resources.action_toggle_ai
import kubriko.creator.generated.resources.action_toggle_search
import kubriko.creator.generated.resources.action_toggle_version_control
import kubriko.creator.generated.resources.action_undo
import kubriko.creator.generated.resources.sidebar_filter
import org.jetbrains.compose.resources.StringResource

/**
 * What the menus and the shortcuts ask the app to do, each with its one shortcut, if any: the only table of them, which
 * the key handlers, the menus, and the tooltips all read.
 *
 * @param isMenuAccelerator Whether the system's menu bar takes the shortcut itself, where there is one. One a focused
 *   text field needs, or that has to reach the workspace through it, must not be: the menu bar takes the key before the
 *   field sees it, or beside it.
 */
internal enum class AppAction(
    val label: StringResource,
    val shortcut: AppShortcut? = null,
    val isMenuAccelerator: Boolean = false,
) {
    NEW_PROJECT(Res.string.action_new_project),
    OPEN_PROJECT(Res.string.action_open_project),
    CLOSE_PROJECT(Res.string.action_close_project, AppShortcut(Key.W, "W"), isMenuAccelerator = true),
    SETTINGS(Res.string.action_open_creator_settings, AppShortcut(Key.Comma, ","), isMenuAccelerator = true),
    UNDO(Res.string.action_undo, AppShortcut(Key.Z, "Z")),
    REDO(Res.string.action_redo, AppShortcut(Key.Z, "Z", isShift = true)),
    FILTER_SIDEBAR(Res.string.sidebar_filter, AppShortcut(Key.F, "F")),
    QUICK_OPEN(Res.string.action_quick_open, AppShortcut(Key.P, "P"), isMenuAccelerator = true),
    FIND_IN_PROJECT(Res.string.action_find_in_project, AppShortcut(Key.F, "F", isShift = true)),
    TOGGLE_AI(Res.string.action_toggle_ai),
    TOGGLE_SEARCH(Res.string.action_toggle_search),
    TOGGLE_VERSION_CONTROL(Res.string.action_toggle_version_control),
    PLAY(Res.string.action_play, AppShortcut(Key.R, "R"), isMenuAccelerator = true),
    STOP(Res.string.action_stop, AppShortcut(Key.R, "R", isShift = true), isMenuAccelerator = true),
}

/**
 * The action [key] with Cmd/Ctrl ([isShortcutPressed]), Shift, and Alt asks for, if any: none with Alt, which the
 * system's own shortcuts use.
 */
internal fun appActionOf(key: Key, isShortcutPressed: Boolean, isShiftPressed: Boolean, isAltPressed: Boolean) =
    if (!isShortcutPressed || isAltPressed) null else AppAction.entries.firstOrNull { it.shortcut?.key == key && it.shortcut.isShift == isShiftPressed }
