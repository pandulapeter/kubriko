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
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import com.pandulapeter.kubrikoCreator.ui.components.RowActionsButton
import com.pandulapeter.kubrikoCreator.ui.components.rememberRightClickMenuState
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_open_menu
import org.jetbrains.compose.resources.stringResource

/**
 * The ⋮ button holding the app's menus ([appMenus]) where the system has no menu bar for them.
 */
@Composable
internal fun AppMenuButton(
    modifier: Modifier = Modifier,
) {
    val actions = LocalAppActions.current
    RowActionsButton(
        modifier = modifier,
        menu = rememberRightClickMenuState(),
        label = Res.string.action_open_menu,
        actions = appMenus(isAiEnabled = LocalIsAiEnabled.current, hasSystemMenuBar = false).map { menu ->
            ContextAction(
                label = stringResource(menu.title),
                children = menu.actions.map { action ->
                    ContextAction(
                        label = stringResource(action.label),
                        shortcut = action.shortcut?.label(),
                        isEnabled = actions[action] != null,
                    ) { actions[action]?.invoke() }
                },
            )
        },
    )
}
