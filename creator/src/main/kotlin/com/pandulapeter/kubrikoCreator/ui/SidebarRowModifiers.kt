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

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.semantics.focused
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.RightClickMenuState

/**
 * The sidebar's [SidebarWalk], or null for a row shown elsewhere.
 */
internal val LocalSidebarWalk = staticCompositionLocalOf<SidebarWalk?> { null }

/**
 * The key of the sidebar's row this is in ([SidebarRow.key]).
 */
internal val LocalSidebarRowKey = compositionLocalOf<String?> { null }

/**
 * Makes the sidebar's list hold the focus for all of its rows, and walked by the keys [walk] takes.
 */
internal fun Modifier.walkedBy(walk: SidebarWalk, tree: SidebarTree): Modifier = focusRequester(walk.focus)
    .onFocusChanged { walk.onFocusChanged(it.hasFocus) }
    .onKeyEvent { walk.onKeyEvent(it, tree) }
    .focusable()

/**
 * Makes a row of the sidebar do [onClick], if anything, when it is clicked, and what the keys ask of it while they are at
 * it, which is marked the way a hovered row is, and outlined. The row itself never takes the focus, which the list keeps.
 *
 * @param actions What its [menu] offers.
 */
@Composable
internal fun Modifier.sidebarRow(
    onClick: (() -> Unit)?,
    actions: List<ContextAction>,
    menu: RightClickMenuState,
    isSelected: Boolean = false,
): Modifier {
    val walk = LocalSidebarWalk.current
    val key = LocalSidebarRowKey.current
    if (walk != null && key != null) {
        SideEffect { walk.register(key, SidebarWalk.RowHandle(onClick, actions, menu, isSelected)) }
        DisposableEffect(walk, key) { onDispose { walk.unregister(key) } }
        LaunchedEffect(menu.isOpen) { if (menu.isOpen && !walk.isAt(key)) walk.onPointedAt(key) }
    }
    val isCurrent = isAtSidebarKeys()
    val clicked = onClick?.let {
        {
            if (walk != null && key != null) walk.onPointedAt(key)
            it()
        }
    }
    return this
        .semantics(mergeDescendants = true) { if (isCurrent) focused = true }
        .then(
            if (isCurrent) {
                Modifier
                    .background(MaterialTheme.colorScheme.onSurface.copy(alpha = HOVER_ALPHA))
                    .border(1.dp, MaterialTheme.colorScheme.outline)
            } else {
                Modifier
            },
        )
        .then(if (clicked == null) Modifier else Modifier.focusProperties { canFocus = walk == null }.clickable(onClick = clicked))
}

/**
 * Whether the row this is in shows that the keys are at it, when it shows its buttons as a hovered one does.
 */
@Composable
internal fun isAtSidebarKeys(): Boolean {
    val walk = LocalSidebarWalk.current ?: return false
    val key = LocalSidebarRowKey.current
    val isShown by remember(walk, key) { derivedStateOf { walk.isShownAt(key) } }
    return isShown
}

/**
 * Lets Tab reach this button of a sidebar row only while the keys are at the row, so that it leads from the list to its
 * current row's buttons and then out, not through every row's.
 */
@Composable
internal fun Modifier.sidebarRowButton(): Modifier {
    val walk = LocalSidebarWalk.current ?: return this
    val key = LocalSidebarRowKey.current
    return focusProperties { canFocus = walk.isAt(key) }
}

/**
 * How strongly the row the keys are at is tinted, the same as a hovered one.
 */
private const val HOVER_ALPHA = 0.08f
