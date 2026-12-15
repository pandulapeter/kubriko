/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.window

import androidx.compose.runtime.Composable
import androidx.compose.ui.input.key.KeyShortcut
import androidx.compose.ui.window.FrameWindowScope
import androidx.compose.ui.window.MenuBar
import com.pandulapeter.kubrikoCreator.ui.AppAction
import com.pandulapeter.kubrikoCreator.ui.AppActions
import com.pandulapeter.kubrikoCreator.ui.appMenus
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.menu_entry_with_shortcut
import org.jetbrains.compose.resources.stringResource

/**
 * The app's menus in the system's menu bar, where it has one ([AppActions.hasSystemMenuBar]); elsewhere the bar would sit
 * inside the window, under its title bar, so the workspace's toolbar holds them instead.
 */
@Composable
internal fun FrameWindowScope.CreatorMenuBar(
    actions: AppActions,
    isAiEnabled: Boolean,
) {
    if (!actions.hasSystemMenuBar) return
    MenuBar {
        appMenus(isAiEnabled = isAiEnabled, hasSystemMenuBar = true).forEach { menu ->
            Menu(stringResource(menu.title)) {
                menu.actions.forEach { action ->
                    Item(
                        text = menuBarText(action),
                        enabled = actions[action] != null,
                        shortcut = action.menuBarShortcut(),
                        onClick = { actions[action]?.invoke() },
                    )
                }
            }
        }
    }
}

/**
 * The accelerator the menu bar runs [AppAction] by, only for one no text field needs.
 */
private fun AppAction.menuBarShortcut() = shortcut?.takeIf { isMenuAccelerator }?.let { KeyShortcut(key = it.key, meta = true, shift = it.isShift) }

/**
 * The entry's text, which names the shortcut the menu bar doesn't take and so wouldn't show.
 */
@Composable
private fun menuBarText(action: AppAction): String {
    val label = stringResource(action.label)
    val shortcut = action.shortcut?.takeUnless { action.isMenuAccelerator } ?: return label
    return stringResource(Res.string.menu_entry_with_shortcut, label, shortcut.label())
}
