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

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.PanelHeader
import com.pandulapeter.kubrikoCreator.ui.components.RowActionsButton
import com.pandulapeter.kubrikoCreator.ui.components.hoverReveal
import com.pandulapeter.kubrikoCreator.ui.components.rememberHoverRevealState
import com.pandulapeter.kubrikoCreator.ui.components.rememberRightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.components.revealedWhen
import com.pandulapeter.kubrikoCreator.ui.components.rightClickMenu
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_more_options
import org.jetbrains.compose.resources.DrawableResource

/**
 * The header of a sidebar group that closes (files, the Game group), opened and closed by a click, with [subfolderActions] before its chevron while it
 * holds folders, and its content [indent] levels in, as the module it belongs to is. While it [isEmpty], it is faded and
 * opens nothing.
 */
@Composable
internal fun SidebarClosableHeader(
    icon: DrawableResource,
    title: String,
    accent: Accent,
    indent: Int,
    isExpanded: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier,
    isEmpty: Boolean = false,
    subfolderActions: SubfolderActions? = null,
    actions: List<ContextAction> = emptyList(),
) {
    val hover = rememberHoverRevealState()
    val menu = rememberRightClickMenuState()
    val isPointedAt = hover.isActive || isAtSidebarKeys()
    PanelHeader(
        modifier = modifier
            .then(if (isEmpty) Modifier.alpha(EMPTY_GROUP_ALPHA) else Modifier)
            .sidebarRow(onClick = onToggle.takeUnless { isEmpty }, actions = actions, menu = menu)
            .hoverReveal(hover)
            .then(if (actions.isEmpty()) Modifier else Modifier.rightClickMenu(menu))
            .padding(start = SIDEBAR_INDENT * indent),
        icon = icon,
        title = title,
        accent = accent,
    ) {
        if (subfolderActions != null) {
            ExpandCollapseButtons(
                isShown = isPointedAt,
                actions = subfolderActions,
            )
        }
        if (!isEmpty) {
            SidebarChevron(
                modifier = Modifier.padding(end = if (actions.isEmpty()) 8.dp else 0.dp).size(16.dp),
                isExpanded = isExpanded,
            )
        }
        if (actions.isNotEmpty()) {
            RowActionsButton(
                modifier = Modifier.sidebarRowButton().revealedWhen(isPointedAt || menu.isOpen),
                menu = menu,
                actions = actions,
                label = Res.string.action_more_options,
            )
        }
    }
}
