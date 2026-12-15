/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalComposeUiApi::class)

package com.pandulapeter.kubrikoCreator.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.Res
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.ic_check
import com.pandulapeter.kubrikoCreator.uiComponents.generated.resources.ic_chevron_right
import org.jetbrains.compose.resources.painterResource

/**
 * The menu of [actions] that opens right where the element with [rightClickMenu] of [state] was right-clicked (or under the
 * button that opened it): a [Popover] holding compact rows, as tall as the window lets it, which scrolls when they are
 * still too many, its scrolling reaching the popover's edges and the edge with more beyond it fading out. An action with children opens their menu beside it when pointed at or clicked, and choosing in it
 * closes every menu. Up and Down go through the entries, and Enter chooses one. Every menu of Kubriko Creator is one.
 */
@Composable
public fun RightClickMenu(
    state: RightClickMenuState,
    actions: List<ContextAction>,
): Unit = MenuLevel(state = state, actions = actions, onChosen = state::close, isSubmenu = false)

/**
 * One menu of [actions] open while [state] is, with the submenu of the entry that has one open beside it; [onChosen]
 * closes every menu above it too. A submenu doesn't take the focus, since a popup that has it takes every pointer event,
 * and the menu under it has to see the pointer move to another of its entries.
 */
@Composable
private fun MenuLevel(
    state: RightClickMenuState,
    actions: List<ContextAction>,
    onChosen: () -> Unit,
    isSubmenu: Boolean,
) {
    if (actions.isEmpty()) return
    val hasIcons = actions.any { it.icon != null || it.isChecked != null }
    val submenu = rememberRightClickMenuState()
    var expandedIndex by remember { mutableStateOf<Int?>(null) }
    val entryCoordinates = remember { HashMap<Int, LayoutCoordinates>() }
    LaunchedEffect(state.isOpen) {
        if (!state.isOpen) {
            expandedIndex = null
            submenu.close()
        }
    }
    fun expand(index: Int?) {
        if (index == expandedIndex) return
        expandedIndex = index
        val coordinates = index?.let(entryCoordinates::get)
        if (coordinates == null) submenu.close() else submenu.openBeside(coordinates)
    }
    Popover(
        state = state,
        isFocusable = !isSubmenu,
        modifier = Modifier.width(IntrinsicSize.Max).widthIn(min = MENU_MINIMUM_WIDTH, max = MENU_MAXIMUM_WIDTH),
    ) {
        val scroll = rememberScrollState()
        Column(
            modifier = (if (isSubmenu) Modifier else Modifier.walkedByArrows(isStartingInside = state.isOpenedByKey)).scrollEdgeFades(scroll, MenuStyle.color).verticalScroll(scroll).padding(vertical = 4.dp),
        ) {
            actions.forEachIndexed { index, action ->
                if (action.isSeparated) HorizontalDivider(Modifier.padding(vertical = 4.dp))
                val hasChildren = action.children.isNotEmpty()
                MenuEntry(
                    modifier = Modifier
                        .onGloballyPositioned { entryCoordinates[index] = it }
                        .onPointerEvent(PointerEventType.Enter) { expand(index.takeIf { hasChildren }) },
                    action = action,
                    hasIcons = hasIcons,
                    isExpanded = expandedIndex == index,
                    onClick = {
                        if (hasChildren) {
                            expand(index)
                        } else {
                            onChosen()
                            action.onClick()
                        }
                    },
                )
            }
        }
    }
    expandedIndex?.let { index ->
        MenuLevel(
            state = submenu,
            actions = actions.getOrNull(index)?.children.orEmpty(),
            onChosen = {
                submenu.close()
                onChosen()
            },
            isSubmenu = true,
        )
    }
}

/**
 * Gives a menu the focus as it opens, so that Up and Down go through its entries, as Tab does; at its first entry right
 * away when [isStartingInside].
 */
@Composable
private fun Modifier.walkedByArrows(isStartingInside: Boolean): Modifier {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(focusRequester) {
        focusRequester.requestFocus()
        if (isStartingInside) focusManager.moveFocus(FocusDirection.Next)
    }
    return focusRequester(focusRequester)
        .onKeyEvent { event ->
            val direction = when (event.key) {
                Key.DirectionDown -> FocusDirection.Next
                Key.DirectionUp -> FocusDirection.Previous
                else -> null
            }
            if (direction != null && event.type == KeyEventType.KeyDown) focusManager.moveFocus(direction)
            direction != null
        }
        .focusable()
}

@Composable
private fun MenuEntry(
    action: ContextAction,
    hasIcons: Boolean,
    isExpanded: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) = Row(
    modifier = modifier
        .fillMaxWidth()
        .background(if (isExpanded) MenuStyle.highlight else Color.Transparent)
        .heightIn(min = MENU_ENTRY_HEIGHT)
        .clickable(enabled = action.isEnabled, onClick = onClick)
        .alpha(if (action.isEnabled) 1f else 0.38f)
        .padding(horizontal = 12.dp, vertical = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val color = when {
        action.isDestructive -> MaterialTheme.colorScheme.error
        action.isCurrent -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val icon = when (action.isChecked) {
        true -> Res.drawable.ic_check
        false -> null
        null -> action.icon
    }
    if (hasIcons) {
        Box(Modifier.size(16.dp)) {
            icon?.let { Icon(modifier = Modifier.size(16.dp), painter = painterResource(it), contentDescription = null, tint = color) }
        }
    }
    Column(
        // An entry with a submenu puts its arrow at the menu's edge, where a submenu opens, and one with a shortcut the
        // shortcut, so they line up.
        modifier = Modifier.weight(1f, fill = action.children.isNotEmpty() || action.shortcut != null),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Text(
            text = action.label,
            style = MaterialTheme.typography.bodyMedium,
            color = color,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        action.description?.let { description ->
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    action.shortcut?.let { shortcut ->
        Text(
            modifier = Modifier.padding(start = 12.dp),
            text = shortcut,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
        )
    }
    if (action.isCurrent) {
        Icon(modifier = Modifier.size(14.dp), painter = painterResource(Res.drawable.ic_check), contentDescription = null, tint = color)
    }
    if (action.children.isNotEmpty()) {
        Icon(modifier = Modifier.size(14.dp), painter = painterResource(Res.drawable.ic_chevron_right), contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private val MENU_MINIMUM_WIDTH = 140.dp
private val MENU_MAXIMUM_WIDTH = 300.dp
private val MENU_ENTRY_HEIGHT = 30.dp
