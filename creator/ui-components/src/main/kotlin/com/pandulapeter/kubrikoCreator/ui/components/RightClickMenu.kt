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
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.onPointerEvent
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.focused
import androidx.compose.ui.semantics.semantics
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
 * closes every menu. Up and Down go through the entries, Enter chooses one, and Right (or Enter) goes into a submenu, which
 * Left or Escape leaves. Every menu of Kubriko Creator is one.
 */
@Composable
public fun RightClickMenu(
    state: RightClickMenuState,
    actions: List<ContextAction>,
): Unit = MenuLevel(state = state, actions = actions, onChosen = state::close, submenuKeys = null, pointer = remember(state.isOpen) { MenuPointer() })

/**
 * One menu of [actions] open while [state] is, with the submenu of the entry that has one open beside it; [onChosen]
 * closes every menu above it too. A submenu doesn't take the focus, since a popup that has it takes every pointer event,
 * and the menu under it has to see the pointer move to another of its entries: the first menu passes the keys on to it
 * through [submenuKeys], which are null for that menu itself. The entries can change while the menu is open, so what is
 * expanded, focused, or at the keys is told by [EntryId], and a submenu is left once its entry, or the one at the keys, goes.
 */
@Composable
private fun MenuLevel(
    state: RightClickMenuState,
    actions: List<ContextAction>,
    onChosen: () -> Unit,
    submenuKeys: SubmenuKeys?,
    pointer: MenuPointer,
) {
    if (actions.isEmpty()) return
    val entries = entriesOf(actions)
    val ids = entries.map { it.id }
    val hasIcons = actions.any { it.icon != null || it.isChecked != null }
    val submenu = rememberRightClickMenuState()
    var expandedId by remember { mutableStateOf<EntryId?>(null) }
    var focusedId by remember { mutableStateOf<EntryId?>(null) }
    val keysOfSubmenu = remember { SubmenuKeys() }
    val entryCoordinates = remember { HashMap<EntryId, LayoutCoordinates>() }
    fun expand(entry: MenuItem?) {
        // A press outside a submenu, such as on the entry it belongs to, closes it on its own.
        if (entry?.id == expandedId && submenu.isOpen == (entry != null)) return
        expandedId = entry?.id
        keysOfSubmenu.leave()
        val coordinates = entry?.let { entryCoordinates[it.id] }
        if (coordinates == null) submenu.close() else submenu.openBeside(coordinates)
    }
    LaunchedEffect(state.isOpen) { if (!state.isOpen) expand(null) }
    val expanded = entries.firstOrNull { it.id == expandedId && it.action.children.isNotEmpty() }
    LaunchedEffect(expanded == null) { if (expanded == null) expand(null) }
    fun choose(entry: MenuItem) {
        when {
            !entry.action.isEnabled -> Unit
            entry.action.children.isNotEmpty() -> expand(entry)
            else -> {
                onChosen()
                entry.action.onClick()
            }
        }
    }
    fun enterSubmenu(entry: MenuItem) {
        expand(entry)
        keysOfSubmenu.enter(entriesOf(entry.action.children))
    }
    if (submenuKeys != null) {
        submenuKeys.onKey = { key, current ->
            val index = ids.indexOf(current)
            val entry = entries.getOrNull(index)
            when {
                entry == null -> submenuKeys.leave()
                keysOfSubmenu.isInside -> keysOfSubmenu.onKey(key)
                key == Key.DirectionDown -> submenuKeys.moveTo(entries.drop(index + 1).firstOrNull { it.action.isEnabled })
                key == Key.DirectionUp -> submenuKeys.moveTo(entries.take(index).lastOrNull { it.action.isEnabled })
                key == Key.DirectionLeft || key == Key.Escape -> submenuKeys.leave()
                entry.action.children.isNotEmpty() -> if (key == Key.DirectionRight || key.choosesAnEntry()) enterSubmenu(entry)
                key.choosesAnEntry() -> choose(entry)
            }
        }
        LaunchedEffect(submenuKeys.current, ids) { if (submenuKeys.isInside && submenuKeys.current !in ids) submenuKeys.leave() }
        DisposableEffect(submenuKeys) { onDispose { submenuKeys.leave() } }
    }
    Popover(
        state = state,
        isFocusable = submenuKeys == null,
        modifier = Modifier.width(IntrinsicSize.Max).widthIn(min = MENU_MINIMUM_WIDTH, max = MENU_MAXIMUM_WIDTH),
    ) {
        val scroll = rememberScrollState()
        Column(
            modifier = if (submenuKeys == null) {
                Modifier
                    .submenuEnteredByKeys(keysOfSubmenu, expandable = { entries.firstOrNull { it.id == focusedId && it.action.children.isNotEmpty() } }, onEnter = ::enterSubmenu)
                    .walkedByArrows(isStartingInside = state.isOpenedByKey, focusedId = focusedId, ids = entries.filter { it.action.isEnabled }.map { it.id })
            } else {
                Modifier
            }.scrollEdgeFades(scroll, MenuStyle.color).verticalScroll(scroll).padding(vertical = 4.dp),
        ) {
            entries.forEach { entry ->
                key(entry.id) {
                    if (entry.action.isSeparated) HorizontalDivider(Modifier.padding(vertical = 4.dp))
                    MenuEntry(
                        modifier = Modifier
                            .onGloballyPositioned { entryCoordinates[entry.id] = it }
                            .onFocusChanged { if (it.isFocused) focusedId = entry.id else if (focusedId == entry.id) focusedId = null }
                            .onPointerMoved(pointer, isIgnoringFirst = { state.isOpenedByKey || submenuKeys?.isInside == true }, openedAt = { state.positionInWindow }) {
                                expand(entry.takeIf { it.action.children.isNotEmpty() })
                                if (submenuKeys?.isInside == true && entry.action.isEnabled) submenuKeys.moveTo(entry)
                            },
                        action = entry.action,
                        hasIcons = hasIcons,
                        isExpanded = expandedId == entry.id,
                        isAtKeys = submenuKeys?.current == entry.id,
                        onClick = { choose(entry) },
                    )
                }
            }
        }
    }
    if (expanded != null) {
        MenuLevel(
            state = submenu,
            actions = expanded.action.children,
            onChosen = {
                submenu.close()
                onChosen()
            },
            submenuKeys = keysOfSubmenu,
            pointer = pointer,
        )
    }
}

/**
 * What tells an entry of a menu from the others while they change: its [ContextAction.identity], and which it is of those
 * having the same one.
 */
private data class EntryId(
    val identity: Any,
    val occurrence: Int,
)

private class MenuItem(
    val id: EntryId,
    val action: ContextAction,
)

private fun entriesOf(actions: List<ContextAction>): List<MenuItem> {
    val occurrences = HashMap<Any, Int>()
    return actions.map { action ->
        val occurrence = occurrences.getOrDefault(action.identity, 0)
        occurrences[action.identity] = occurrence + 1
        MenuItem(EntryId(action.identity, occurrence), action)
    }
}

/**
 * Where the keys are in a submenu, which never has the focus: the menu holding it passes them on ([submenuEnteredByKeys]).
 */
@Stable
private class SubmenuKeys {
    /**
     * The entry the keys are at, or null while they aren't in the submenu.
     */
    var current by mutableStateOf<EntryId?>(null)
        private set
    val isInside get() = current != null

    /**
     * What a key does in the submenu, at the entry [current] was at.
     */
    var onKey: (key: Key, current: EntryId) -> Unit = { _, _ -> }

    fun onKey(key: Key) {
        current?.let { onKey(key, it) }
    }

    fun enter(entries: List<MenuItem>) = moveTo(entries.firstOrNull { it.action.isEnabled })

    fun moveTo(entry: MenuItem?) {
        if (entry != null) current = entry.id
    }

    fun leave() {
        current = null
    }
}

/**
 * Where the pointer was last seen over a menu or its submenus: an entry that scrolls or opens under a pointer at rest gets
 * the same events as one the pointer goes to.
 */
private class MenuPointer {
    private var position: Offset? = null

    /**
     * Whether the pointer went to [newPosition], in the window. The first time it is seen tells that only by not being where
     * the menu was [openedAt] with it, and not at all when [isIgnoringFirst].
     */
    fun hasMovedTo(newPosition: Offset, openedAt: Offset?, isIgnoringFirst: Boolean): Boolean {
        val last = position ?: if (isIgnoringFirst) newPosition else openedAt
        position = newPosition
        return last == null || (newPosition - last).getDistance() > POINTER_REST_TOLERANCE
    }
}

/**
 * Calls [onMoved] when the pointer goes to this element or moves in it, rather than when this moves under the pointer.
 */
@Composable
private fun Modifier.onPointerMoved(
    pointer: MenuPointer,
    isIgnoringFirst: () -> Boolean,
    openedAt: () -> Offset?,
    onMoved: () -> Unit,
): Modifier {
    val coordinates = remember { arrayOfNulls<LayoutCoordinates>(1) }
    val onEvent: AwaitPointerEventScope.(PointerEvent) -> Unit = { event ->
        val position = coordinates[0]?.takeIf { it.isAttached }?.localToWindow(event.changes.first().position)
        if (position != null && pointer.hasMovedTo(position, openedAt(), isIgnoringFirst())) onMoved()
    }
    return onGloballyPositioned { coordinates[0] = it }
        .onPointerEvent(PointerEventType.Enter, onEvent = onEvent)
        .onPointerEvent(PointerEventType.Move, onEvent = onEvent)
}

private fun Key.choosesAnEntry() = this == Key.Enter || this == Key.NumPadEnter || this == Key.Spacebar

/**
 * Takes the keys into the submenu of the entry [expandable] gives, when there is one, on Right or Enter ([onEnter]), and
 * passes every key on to [submenuKeys] while they are in there.
 */
private fun Modifier.submenuEnteredByKeys(
    submenuKeys: SubmenuKeys,
    expandable: () -> MenuItem?,
    onEnter: (MenuItem) -> Unit,
): Modifier = onPreviewKeyEvent { event ->
    val isDown = event.type == KeyEventType.KeyDown
    val entry = expandable()
    when {
        submenuKeys.isInside -> {
            if (isDown) submenuKeys.onKey(event.key)
            true
        }
        entry != null && (event.key == Key.DirectionRight || event.key.choosesAnEntry()) -> {
            if (isDown) onEnter(entry)
            true
        }
        else -> false
    }
}

/**
 * Gives a menu the focus as it opens, so that Up and Down go through its entries, as Tab does; at its first entry right
 * away when [isStartingInside]. It takes the focus back when the entry having it ([focusedId]) is no longer one of [ids], those
 * that can be chosen.
 */
@Composable
private fun Modifier.walkedByArrows(isStartingInside: Boolean, focusedId: EntryId?, ids: List<EntryId>): Modifier {
    val focusRequester = remember { FocusRequester() }
    val focusManager = LocalFocusManager.current
    LaunchedEffect(focusRequester) {
        focusRequester.requestFocus()
        if (isStartingInside) focusManager.moveFocus(FocusDirection.Next)
    }
    val lastFocusedId = remember { arrayOfNulls<EntryId>(1) }
    SideEffect { if (focusedId != null) lastFocusedId[0] = focusedId }
    LaunchedEffect(ids) {
        if (lastFocusedId[0]?.let { it !in ids } == true) {
            lastFocusedId[0] = null
            focusRequester.requestFocus()
        }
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
    isAtKeys: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) = Row(
    modifier = modifier
        .broughtIntoViewWhen(isAtKeys)
        .semantics { if (isAtKeys) focused = true }
        .fillMaxWidth()
        .background(if (isExpanded || isAtKeys) MenuStyle.highlight else Color.Transparent)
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

@Composable
private fun Modifier.broughtIntoViewWhen(isAtKeys: Boolean): Modifier {
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(isAtKeys) { if (isAtKeys) requester.bringIntoView() }
    return bringIntoViewRequester(requester)
}

private val MENU_MINIMUM_WIDTH = 140.dp
private val MENU_MAXIMUM_WIDTH = 300.dp
private val MENU_ENTRY_HEIGHT = 30.dp
private const val POINTER_REST_TOLERANCE = 0.5f
