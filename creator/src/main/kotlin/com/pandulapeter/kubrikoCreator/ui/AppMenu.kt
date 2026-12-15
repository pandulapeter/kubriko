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

import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.menu_edit
import kubriko.creator.generated.resources.menu_file
import kubriko.creator.generated.resources.menu_run
import kubriko.creator.generated.resources.menu_view
import org.jetbrains.compose.resources.StringResource

/**
 * One of the app's menus: in the system's menu bar on macOS, and under the toolbar's menu button elsewhere.
 */
internal class AppMenu(
    val title: StringResource,
    val actions: List<AppAction>,
)

/**
 * The app's menus, without the AI's panel while AI features are off, and without the settings where the system's own app
 * menu has them ([hasSystemMenuBar]).
 */
internal fun appMenus(isAiEnabled: Boolean, hasSystemMenuBar: Boolean) = listOf(
    AppMenu(
        title = Res.string.menu_file,
        actions = listOfNotNull(AppAction.NEW_PROJECT, AppAction.OPEN_PROJECT, AppAction.CLOSE_PROJECT, AppAction.SETTINGS.takeUnless { hasSystemMenuBar }),
    ),
    AppMenu(
        title = Res.string.menu_edit,
        actions = listOf(AppAction.UNDO, AppAction.REDO),
    ),
    AppMenu(
        title = Res.string.menu_view,
        actions = listOfNotNull(
            AppAction.QUICK_OPEN,
            AppAction.FIND_IN_PROJECT,
            AppAction.TOGGLE_AI.takeIf { isAiEnabled },
            AppAction.TOGGLE_SEARCH,
            AppAction.TOGGLE_VERSION_CONTROL,
        ),
    ),
    AppMenu(
        title = Res.string.menu_run,
        actions = listOf(AppAction.PLAY, AppAction.STOP),
    ),
)
