/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator

import com.pandulapeter.kubrikoCreator.ui.AppAction

/**
 * What the menus and the shortcuts do outside the workspace on [screen]: another project is started or opened only from a
 * screen that has nothing unfinished the choice would throw away without asking, and nothing is while the app quits.
 */
internal fun windowActions(
    screen: AppScreen,
    isQuitting: Boolean,
    onNewProject: () -> Unit,
    onPickProject: () -> Unit,
    onCloseProject: () -> Unit,
    onOpenSettings: () -> Unit,
): Map<AppAction, () -> Unit> = buildMap {
    if (isQuitting) return@buildMap
    if (screen is AppScreen.Welcome || screen is AppScreen.Workspace) {
        put(AppAction.NEW_PROJECT, onNewProject)
        put(AppAction.OPEN_PROJECT, onPickProject)
    }
    if (screen is AppScreen.Workspace) put(AppAction.CLOSE_PROJECT, onCloseProject)
    put(AppAction.SETTINGS, onOpenSettings)
}
