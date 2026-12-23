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

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.RightClickMenuState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Walking the sidebar with the keyboard. The list holds the focus as one, and the row the keys are at is kept here by its
 * key rather than by the focus of a row, so that it outlives its row: one deleted, or closed over, leaves the keys at the
 * [closestTo] it, and one renamed is gone back to whenever the project's files bring it back under its new name.
 *
 * @param scope Where the list is scrolled to the row the keys are at.
 */
@Stable
internal class SidebarWalk(
    private val listState: LazyListState,
    private val scope: CoroutineScope,
) {
    /**
     * What a row shown now does, kept up to date by the row itself ([sidebarRow]).
     */
    class RowHandle(
        val onClick: (() -> Unit)?,
        val actions: List<ContextAction>,
        val menu: RightClickMenuState,
        val isSelected: Boolean,
    ) {
        /**
         * Does what the row's menu offers with [shortcut] written after it, if anything.
         */
        fun run(shortcut: String) {
            actions.firstOrNull { it.shortcut == shortcut && it.isEnabled }?.onClick?.invoke()
        }
    }

    /**
     * What is being named in the sidebar; once it is, or isn't after all, the list has the focus again, at the named row.
     */
    val naming = SidebarNamingState(onFinished = ::returnTo)
    val focus = FocusRequester()
    private val handles = HashMap<String, RowHandle>()
    private var rows: Lazy<List<SidebarRow>> = lazyOf(emptyList())
    private var hasFocus by mutableStateOf(false)
    private var isMouseDriven by mutableStateOf(false)
    private var current by mutableStateOf<String?>(null)

    /**
     * The row to go to as soon as it is listed, unless the keys or the focus go elsewhere first.
     */
    private var awaited: String? = null
    private var position = 0

    /**
     * The row to scroll to as soon as it is listed, which the keys don't go to.
     */
    private var shownNext: String? = null

    /**
     * Whether the list is being given the focus, which it loses for a moment when it takes it back from what is in it.
     */
    private var isTakingFocus = false
    private var ancestors = emptyList<String>()

    /**
     * The key deleting a row until it is let go, since one held down would delete the rows after it too.
     */
    private var heldRemoveKey: Key? = null

    /**
     * Whether the keys are at the row of [key].
     */
    fun isAt(key: String?) = hasFocus && naming.current == null && current == key

    /**
     * Whether the row of [key] shows that the keys are at it, which it doesn't after a click, where the pointer says so.
     */
    fun isShownAt(key: String?) = isAt(key) && !isMouseDriven

    /**
     * Takes the [rows] of the list as it was just built; [settle] follows once it is laid out.
     */
    fun onListBuilt(rows: Lazy<List<SidebarRow>>) {
        this.rows = rows
    }

    /**
     * Goes to the [awaited] row if it is listed by now, and on to the closest one if the current one is gone.
     */
    fun settle() {
        scrollToShownNext()
        if (!hasFocus || naming.current != null) return
        val rows = rows.value
        val awaitedRow = awaited?.let { key -> rows.firstOrNull { it.key == key } }
        val currentIndex = rows.indexOfFirst { it.key == current }
        when {
            awaitedRow != null -> goTo(awaitedRow)
            currentIndex >= 0 -> remember(rows, currentIndex)
            awaited != null -> Unit
            current == null -> (rows.firstOrNull { handles[it.key]?.isSelected == true } ?: rows.firstOrNull())?.let(::goTo)
            else -> rows.closestTo(ancestors, position)?.let(::goTo)
        }
    }

    /**
     * Scrolls to the row of [key], as little as it takes, once it is listed, leaving the focus and the keys where they are;
     * with null, no longer to the one before.
     */
    fun show(key: String?) {
        shownNext = key
        scrollToShownNext()
    }

    private fun scrollToShownNext() {
        val key = shownNext ?: return
        // A row on the screen, as one just clicked is, takes no going through the keys of every row.
        val index = listState.layoutInfo.visibleItemsInfo.firstOrNull { it.key == key }?.index ?: rows.value.firstOrNull { it.key == key }?.index ?: return
        shownNext = null
        scope.launch { listState.keepInView(index) }
    }

    fun onFocusChanged(hasFocus: Boolean) {
        if (hasFocus == this.hasFocus) return
        this.hasFocus = hasFocus
        if (isTakingFocus) return
        if (hasFocus) {
            settle()
            if (naming.current == null && !isMouseDriven) rows.value.firstOrNull { it.key == current }?.let(::goTo)
        } else {
            awaited = null
            isMouseDriven = false
            heldRemoveKey = null
        }
    }

    /**
     * Gives the list the focus at its first row, from the field above it.
     */
    fun enterFromAbove() {
        val first = rows.value.firstOrNull() ?: return
        isMouseDriven = false
        goTo(first)
        takeFocus()
    }

    /**
     * Goes to the row of [key] as it is clicked or its menu opens, so that the keys go on from it.
     */
    fun onPointedAt(key: String) {
        awaited = null
        isMouseDriven = true
        current = key
        remember(rows.value, rows.value.indexOfFirst { it.key == key })
        takeFocus()
    }

    fun register(key: String, handle: RowHandle) {
        handles[key] = handle
    }

    fun unregister(key: String) {
        handles.remove(key)
    }

    /**
     * Takes the keys that walk the sidebar while nothing is being named: those that [step], Enter or Space for the row's click,
     * [RENAME_SHORTCUT] for its Rename, those of [ROW_SHORTCUTS] for the action of its menu that has them, and Shift+F10 or
     * the menu key for its menu.
     *
     * @return Whether [event] was one of them.
     */
    fun onKeyEvent(event: KeyEvent, tree: SidebarTree): Boolean {
        if (event.type == KeyEventType.KeyUp && event.key == heldRemoveKey) heldRemoveKey = null
        if (event.type != KeyEventType.KeyDown || naming.current != null) return false
        val shortcut = ListShortcut.of(event)?.takeIf { it in ROW_SHORTCUTS }
        if (shortcut == null && (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed)) return false
        val move = SidebarMove.of(event.key)
        when {
            shortcut != null -> if (event.key != heldRemoveKey) {
                if (shortcut == ListShortcut.REMOVE) heldRemoveKey = event.key
                act { handle -> handle.run(shortcut.shortcut.label()) }
            }
            event.isMenuKey -> act { handle -> if (handle.actions.isNotEmpty()) handle.menu.openByKey() }
            event.isShiftPressed -> return false
            event.key == Key.F2 -> act { handle -> handle.run(RENAME_SHORTCUT) }
            event.key == Key.Enter || event.key == Key.NumPadEnter || event.key == Key.Spacebar -> act { handle -> handle.onClick?.invoke() }
            move != null -> {
                // The button of the row the keys were at can't keep the focus once they are at another.
                takeFocus()
                when (val step = rows.value.step(current, move)) {
                    is SidebarStep.GoTo -> goTo(step.row)
                    is SidebarStep.Toggle -> tree.toggle(step.treeKey)
                    null -> Unit
                }
            }
            else -> return false
        }
        isMouseDriven = false
        return true
    }

    private fun returnTo(rowKey: String?) {
        awaited = rowKey
        isMouseDriven = false
        takeFocus()
        settle()
    }

    private fun takeFocus() {
        isTakingFocus = true
        focus.requestFocus()
        isTakingFocus = false
    }

    private fun goTo(row: SidebarRow) {
        awaited = null
        current = row.key
        remember(rows.value, rows.value.indexOf(row))
        scope.launch { listState.keepInView(row.index) }
    }

    private fun remember(rows: List<SidebarRow>, index: Int) {
        val row = rows.getOrNull(index) ?: return
        position = index
        ancestors = rows.ancestorsOf(row)
    }

    /**
     * Does [action] with the current row, once it is scrolled into view, where its menu opens and its name is typed.
     */
    private fun act(action: (RowHandle) -> Unit) {
        val row = rows.value.firstOrNull { it.key == current } ?: return
        scope.launch {
            if (listState.layoutInfo.visibleItemsInfo.none { it.key == row.key }) {
                listState.keepInView(row.index)
                withFrameNanos { }
            }
            handles[row.key]?.let(action)
        }
    }

    private companion object {
        val ROW_SHORTCUTS = setOf(ListShortcut.DUPLICATE, ListShortcut.REMOVE)
    }
}

/**
 * Remembers the [SidebarWalk] of the list scrolled by [listState].
 */
@Composable
internal fun rememberSidebarWalk(listState: LazyListState): SidebarWalk {
    val scope = rememberCoroutineScope()
    return remember(listState, scope) { SidebarWalk(listState, scope) }
}
