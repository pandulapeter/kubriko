/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.ui.ListFocus
import com.pandulapeter.kubrikoCreator.ui.ListShortcut
import com.pandulapeter.kubrikoCreator.ui.components.RightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.isMenuKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource

/**
 * What the keys and the menus do in the list of a type's Events, where the keys are always at the Event shown.
 *
 * @param scope Where the clipboard is read.
 * @param lists Where Right leads to the Blocks, and what is copied goes to.
 */
@Stable
internal class EventListState(
    private val scope: CoroutineScope,
    private val lists: EditorLists,
) {
    /**
     * The [events] shown, of which the one at [selectedIndex] is the one whose Blocks are, and what can be done with them.
     *
     * @param isCurrent Whether [events] are still the type's: once they are others, as when the AI just changed them, an index
     *   would be another Event's, so nothing is done.
     */
    class Shown(
        val events: List<EventDefinition>,
        val keys: List<Long>,
        val selectedIndex: Int?,
        val isCurrent: () -> Boolean,
        val onSelected: (Int) -> Unit,
        val onMoved: ((index: Int, targetIndex: Int) -> Unit)?,
        val onRemoved: (Int) -> Unit,
        val onInserted: (EventDefinition, index: Int) -> Rejection?,
    ) {
        val selectedKey get() = selectedIndex?.let(keys::getOrNull)
    }

    val focus = ListFocus()

    /**
     * The menu of the list while it has no Events.
     */
    val emptyMenu = RightClickMenuState()

    /**
     * Why the last thing asked for couldn't be done, until the next one or [dismissNote].
     */
    var note by mutableStateOf<RefusedChange?>(null)
        private set

    /**
     * Why there is nothing the open menu could paste, or null if there is, or until that is known: a paste chosen by then
     * reads the clipboard itself, and says why nothing came of it.
     */
    var pasteProblem by mutableStateOf<StringResource?>(null)
        private set
    private var shown: Shown? = null
    private val menus = HashMap<Long, RightClickMenuState>()

    /**
     * The Event selected, from the moment it is asked for here rather than once it is shown, since it may be gone by then.
     */
    private var selectedKey: Long? = null

    /**
     * The Event removed here, whose neighbor being selected in its place is no surprise.
     */
    private var removedKey: Long? = null

    /**
     * Whether another Event was selected in the place of one that someone else (the AI, an undo) removed, which a Remove key
     * pressed at that moment wasn't meant for.
     */
    private var isSelectedInPlace = false

    fun follow(shown: Shown) {
        val selected = selectedKey
        this.shown = shown
        selectedKey = shown.selectedKey
        if (selected != null && selected !in shown.keys && selected != removedKey) isSelectedInPlace = true
    }

    /**
     * Keeps the [menu] of the row of [key] for the keys, or forgets it for null.
     */
    fun register(key: Long, menu: RightClickMenuState?) {
        if (menu == null) menus.remove(key) else menus[key] = menu
    }

    fun onClicked(index: Int) {
        note = null
        isSelectedInPlace = false
        shown?.let { select(it, index) }
        focus.take()
    }

    private fun select(shown: Shown, index: Int) {
        selectedKey = shown.keys.getOrNull(index)
        shown.onSelected(index)
    }

    /**
     * Learns what the menu just opened can paste, and forgets it once it is closed, which cancels this.
     */
    suspend fun whileMenuIsOpen(): Nothing = try {
        pasteProblem = (lists.clipboard.event() as? Copied.Missing)?.reason
        awaitCancellation()
    } finally {
        pasteProblem = null
    }

    fun dismissNote() {
        note = null
    }

    /**
     * Does what [shortcut] says with the Event of [key], or with none for a paste into a type without Events.
     */
    fun act(shortcut: ListShortcut, key: Long?) {
        note = null
        val shown = shown ?: return
        if (shortcut == ListShortcut.PASTE) return paste(key)
        val index = shown.keys.indexOf(key)
        val event = shown.events.getOrNull(index) ?: return
        if (shortcut == ListShortcut.COPY) {
            copy(event)
            return
        }
        if (!shown.isCurrent()) return
        when (shortcut) {
            ListShortcut.DUPLICATE -> insert(shown, event, index + 1, isPaste = false)
            ListShortcut.MOVE_UP -> if (index > 0) shown.onMoved?.invoke(index, index - 1)
            ListShortcut.MOVE_DOWN -> if (index < shown.events.lastIndex) shown.onMoved?.invoke(index, index + 1)
            ListShortcut.REMOVE -> {
                removedKey = key
                shown.onRemoved(index)
            }
            ListShortcut.COPY, ListShortcut.CUT, ListShortcut.PASTE, ListShortcut.SELECT_ALL -> Unit
        }
    }

    fun copy(event: EventDefinition) {
        note = lists.clipboard.copy(event)?.let(RefusedChange::ClipboardProblem)
    }

    /**
     * Takes the keys pressed while the list holds the focus, returning whether [event] was one of them.
     */
    fun onKeyEvent(event: KeyEvent): Boolean {
        val shown = shown ?: return false
        if (!focus.isHeld || event.type != KeyEventType.KeyDown) return false
        val selected = shown.selectedKey ?: return shown.events.isEmpty() && onKeyEventWithoutEvents(event)
        val wasSelectedInPlace = isSelectedInPlace
        isSelectedInPlace = false
        if (event.isMenuKey) {
            menus[selected]?.openByKey()
            return true
        }
        when (val shortcut = ListShortcut.of(event)) {
            null -> Unit
            ListShortcut.CUT, ListShortcut.SELECT_ALL -> return false
            else -> {
                if (shortcut != ListShortcut.REMOVE || !wasSelectedInPlace) act(shortcut, selected)
                return true
            }
        }
        if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed || event.isShiftPressed) return false
        return onPlainKey(event.key, shown)
    }

    /**
     * Takes the keys that do something where there is nothing to select: those that paste, open the menu, and put the [note] away.
     */
    private fun onKeyEventWithoutEvents(event: KeyEvent): Boolean {
        when {
            event.isMenuKey -> emptyMenu.openByKey()
            ListShortcut.of(event) == ListShortcut.PASTE -> act(ListShortcut.PASTE, key = null)
            event.key == Key.Escape && note != null -> note = null
            else -> return false
        }
        return true
    }

    private fun onPlainKey(key: Key, shown: Shown): Boolean {
        val selectedIndex = shown.selectedIndex ?: return false
        val index = when (key) {
            Key.DirectionUp -> selectedIndex - 1
            Key.DirectionDown -> selectedIndex + 1
            Key.MoveHome -> 0
            Key.MoveEnd -> shown.events.lastIndex
            Key.DirectionRight, Key.Enter, Key.NumPadEnter -> return lists.enterBlocks()
            Key.Escape -> return (note != null).also { note = null }
            else -> return false
        }
        note = null
        if (index in shown.events.indices && index != selectedIndex) select(shown, index)
        return true
    }

    /**
     * Adds the Event on the clipboard after the one of [key] once it is read, or as the last one.
     */
    private fun paste(key: Long?) {
        scope.launch {
            val event = when (val copied = lists.clipboard.event()) {
                is Copied.Missing -> {
                    note = RefusedChange.ClipboardProblem(copied.reason)
                    return@launch
                }
                is Copied.Found -> copied.value
            }
            val shown = shown?.takeIf { it.isCurrent() } ?: return@launch
            insert(shown, event, shown.keys.indexOf(key).let { if (it < 0) shown.events.size else it + 1 }, isPaste = true)
        }
    }

    private fun insert(shown: Shown, event: EventDefinition, index: Int, isPaste: Boolean) {
        note = shown.onInserted(event, index)?.let { RefusedChange.Rejected(it, isPaste) }
    }
}

/**
 * Remembers the [EventListState] of the list in one editor's [lists].
 */
@Composable
internal fun rememberEventListState(lists: EditorLists): EventListState {
    val scope = rememberCoroutineScope()
    return remember(scope, lists) { EventListState(scope, lists) }
}
