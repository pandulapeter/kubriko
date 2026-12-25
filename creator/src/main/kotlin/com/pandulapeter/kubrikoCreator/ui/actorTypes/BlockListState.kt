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
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.ui.ListFocus
import com.pandulapeter.kubrikoCreator.ui.ListShortcut
import com.pandulapeter.kubrikoCreator.ui.components.RightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.keepInView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import org.jetbrains.compose.resources.StringResource

/**
 * Selecting the Blocks of the Event shown, and what the keys and the menus do to those selected.
 *
 * @param scope Where the list is scrolled to the Block the keys are at, and the clipboard is read.
 * @param lists Where Left leads back to the Events, and what is copied goes to.
 */
@Stable
internal class BlockListState(
    private val listState: LazyListState,
    private val scope: CoroutineScope,
    private val lists: EditorLists,
) {
    /**
     * What the keys reach in the row of a Block: its menu, and its [fields] when it [hasFields].
     */
    class Row {
        val menu = RightClickMenuState()
        val fields = FocusRequester()
        var hasFields = false
    }

    val selection = BlockSelection()
    val focus = ListFocus()

    /**
     * The key of the Block whose fields are open where Blocks read as sentences until then ([TypePage]): the one last clicked,
     * or entered, while the keys are still at it.
     */
    var openedKey by mutableStateOf<Long?>(null)
        private set

    /**
     * The item of the lazy list that shows the Block at an index.
     */
    var itemOf: (index: Int) -> Int = { ITEMS_ABOVE_BLOCKS + it }

    /**
     * Goes on past the last Block, or the first one going up, returning whether there is anywhere to go.
     */
    var goPastEnd: (isDown: Boolean) -> Boolean = { false }

    /**
     * Starts writing a line after the Block of a key, or at the end without one, returning whether lines can be written here.
     */
    var writeAfter: (key: Long?) -> Boolean = { false }

    /**
     * Takes a text that is no copied Blocks, to be pasted after the Block of a key, or at the end without one; null where that
     * can't be read.
     */
    var pasteText: ((text: String, after: Long?) -> Unit)? = null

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

    /**
     * The menu of the list while it has no Blocks.
     */
    val emptyMenu = RightClickMenuState()
    private val rows = HashMap<Long, Row>()
    private var keys by mutableStateOf(emptyList<Long>())
    private var actions: BlockRangeActions? = null
    private var isDragging = false

    /**
     * Takes what the list shows now: its [blocks], with their [keys] and [nesting], what changes them, and whether one is
     * being dragged, when the keys do nothing.
     */
    fun follow(blocks: List<BlockDefinition>, keys: List<Long>, nesting: List<BlockNesting>, actions: BlockRangeActions, isDragging: Boolean) {
        this.keys = keys
        this.actions = actions
        this.isDragging = isDragging
        if (selection.follow(blocks, keys, nesting)) selection.placeIn(keys)?.let(::show)
    }

    /**
     * The gap after the Block of [key], or the last one without one, or once it is gone.
     */
    fun gapAfter(key: Long?): Int = keys.indexOfFirst { it == key }.takeIf { it >= 0 }?.plus(1) ?: keys.size

    fun register(key: Long, row: Row) {
        rows[key] = row
    }

    fun unregister(key: Long, row: Row) {
        if (rows[key] === row) rows.remove(key)
    }

    /**
     * Selects the Block of [key] as it is clicked, or everything up to it while [isExtending].
     */
    fun onClicked(key: Long, isExtending: Boolean) {
        note = null
        if (isExtending) selection.extendTo(key) else selection.select(key)
        openedKey = key.takeIf { !isExtending }
        focus.take()
    }

    /**
     * Selects nothing, as empty space is clicked.
     */
    fun onEmptySpaceClicked() {
        note = null
        openedKey = null
        selection.clear()
        focus.take()
    }

    /**
     * Selects the Block of [key] as its menu opens, unless it is selected already, when the menu is for all that are, and
     * goes on as [whileMenuIsOpen] does.
     */
    suspend fun whileMenuIsOpen(key: Long): Nothing {
        if (!isSelected(key)) selection.select(key)
        whileMenuIsOpen()
    }

    /**
     * Learns what the menu just opened can paste, and forgets it once it is closed, which cancels this.
     */
    suspend fun whileMenuIsOpen(): Nothing {
        if (!focus.isHeld) focus.take()
        try {
            pasteProblem = (lists.clipboard.blocks() as? Copied.Missing)?.reason?.takeIf { pasteText == null || lists.clipboard.plainText() == null }
            awaitCancellation()
        } finally {
            pasteProblem = null
        }
    }

    /**
     * Does what the menu of the Block of [key] offers.
     */
    fun onChosen(key: Long, shortcut: ListShortcut) {
        if (!isSelected(key)) selection.select(key)
        onChosen(shortcut)
    }

    /**
     * Does what the menu of the list without Blocks offers.
     */
    fun onChosen(shortcut: ListShortcut) {
        note = null
        act(shortcut)
    }

    /**
     * Removes the Block of [key] alone, whichever are selected.
     */
    fun onRemoveOnly(key: Long) {
        note = null
        keys.indexOf(key).takeIf { it >= 0 }?.let { index -> take(actions?.removeOnly(selection.blocks, index)) }
    }

    /**
     * Puts the Blocks of the custom Block the Block of [key] calls in its place, or [everywhere] it is called.
     */
    fun putBlocksBack(key: Long, everywhere: Boolean) {
        note = keys.indexOf(key).takeIf { it >= 0 }?.let { actions?.putBlocksBack(it, everywhere) }?.let { RefusedChange.Rejected(it, isPaste = false) }
    }

    /**
     * Selects the Block of [key] when [event] leaves its fields, before it gives the focus back to the list ([onKeyEvent]).
     */
    fun onKeyEventInRow(key: Long, event: KeyEvent): Boolean {
        if (event.isEscape) selection.select(key)
        return false
    }

    fun closeOpened() {
        openedKey = null
    }

    fun copyPlain(text: String) {
        note = lists.clipboard.copyPlain(text)?.let(RefusedChange::ClipboardProblem)
    }

    fun dismissNote() {
        note = null
    }

    /**
     * Takes the keys pressed while the list holds the focus ([BlockListKey]). Escape in one of its fields, which the field
     * left, gives the focus back to the list, and every other key in a field is the field's.
     *
     * @return Whether [event] was taken.
     */
    fun onKeyEvent(event: KeyEvent): Boolean {
        if (!focus.isHeld) return event.isEscape && focus.take()
        if (isDragging) return false
        val key = BlockListKey.of(event) ?: return false
        val hadNote = note != null
        note = null
        when (key) {
            is BlockListKey.Move -> move(key.by, key.isExtending)
            is BlockListKey.Jump -> {
                openedKey = null
                selection.jump(key.isToEnd, key.isExtending)?.let(::show)
            }
            is BlockListKey.Act -> act(key.shortcut)
            BlockListKey.OpenMenu -> if (keys.isEmpty()) emptyMenu.openByKey() else withRowAtKeys { it.menu.openByKey() }
            BlockListKey.EnterFields -> {
                openedKey = selection.placeIn(keys)?.let(keys::get)
                withRowAtKeys(isOpening = true) { if (it.hasFields) it.fields.requestFocus() }
            }
            BlockListKey.Write -> return writeAfter(selection.range?.let { keys.getOrNull(it.last) })
            BlockListKey.Leave -> return lists.enterEvents()
            BlockListKey.Clear -> {
                if (!hadNote && selection.range == null) return false
                if (!hadNote) {
                    openedKey = null
                    selection.clear()
                }
            }
        }
        return true
    }

    /**
     * Selects the Block of [key], one of another Event the list shows from now on, and scrolls to it.
     */
    fun goTo(key: Long, item: Int) {
        openedKey = null
        selection.select(key)
        scope.launch { listState.keepInView(item) }
    }

    private fun move(by: Int, isExtending: Boolean) {
        openedKey = null
        val isAtEnd = selection.range != null && selection.placeIn(keys) == if (by > 0) keys.lastIndex else 0
        if (!isExtending && (isAtEnd || keys.isEmpty()) && goPastEnd(by > 0)) return
        selection.move(by, isExtending)?.let(::show)
    }

    private fun act(shortcut: ListShortcut) {
        when (shortcut) {
            ListShortcut.SELECT_ALL -> selection.selectAll()
            ListShortcut.PASTE -> paste()
            else -> selection.range?.let { actOn(it, shortcut) }
        }
    }

    private fun actOn(range: IntRange, shortcut: ListShortcut) {
        val actions = actions ?: return
        val blocks = selection.blocks
        when (shortcut) {
            ListShortcut.COPY -> copy(blocks, range)
            ListShortcut.CUT -> if (copy(blocks, range)) take(actions.remove(blocks, range))
            ListShortcut.DUPLICATE -> if (blocks.canBeCopied(range)) take(actions.duplicate(blocks, range))
            ListShortcut.MOVE_UP -> take(actions.move(blocks, range, isUp = true))
            ListShortcut.MOVE_DOWN -> take(actions.move(blocks, range, isUp = false))
            ListShortcut.REMOVE -> take(actions.remove(blocks, range))
            ListShortcut.SELECT_ALL, ListShortcut.PASTE -> Unit
        }
    }

    /**
     * Copies the Blocks at [range], returning whether they are on the clipboard, and can be pasted from there.
     */
    private fun copy(blocks: List<BlockDefinition>, range: IntRange): Boolean {
        if (!blocks.canBeCopied(range)) return false
        note = lists.clipboard.copy(blocks.slice(range))?.let(RefusedChange::ClipboardProblem)
        return note == null
    }

    /**
     * Adds the Blocks on the clipboard after those selected once it is read, or at the Event's end.
     */
    private fun paste() {
        scope.launch {
            when (val copied = lists.clipboard.blocks()) {
                is Copied.Missing -> {
                    val pasteText = pasteText
                    val text = if (pasteText == null) null else lists.clipboard.plainText()
                    if (pasteText == null || text == null) note = RefusedChange.ClipboardProblem(copied.reason) else pasteText(text, selection.range?.let { keys.getOrNull(it.last) } ?: keys.lastOrNull())
                }
                is Copied.Found -> {
                    val blocks = selection.blocks
                    take(actions?.paste(blocks, index = selection.range?.let { it.last + 1 } ?: blocks.size, copied.value), isPaste = true)
                }
            }
        }
    }

    private fun take(outcome: BlockRangeOutcome?, isPaste: Boolean = false) {
        when (outcome) {
            is BlockRangeOutcome.Done -> outcome.selected?.let { selection.selectAfter(outcome.blocks, it) }
            is BlockRangeOutcome.Refused -> note = RefusedChange.Rejected(outcome.rejection, isPaste)
            null -> Unit
        }
    }

    private fun isSelected(key: Long) = selection.range?.contains(keys.indexOf(key)) == true

    private fun show(index: Int) {
        scope.launch { listState.keepInView(itemOf(index)) }
    }

    /**
     * Does [action] with the row the keys are at, once it is scrolled into view, and if [isOpening], once its fields show.
     */
    private fun withRowAtKeys(isOpening: Boolean = false, action: (Row) -> Unit) {
        val index = selection.placeIn(keys) ?: return
        val key = keys[index]
        scope.launch {
            listState.keepInView(itemOf(index))
            if (key !in rows) withFrameNanos { }
            if (isOpening && rows[key]?.hasFields == false) repeat(FRAMES_TO_OPEN) { withFrameNanos { } }
            rows[key]?.let(action)
        }
    }
}

/**
 * How many frames a row's fields take to be there once they are shown: one composes them, and the next one starts after it.
 */
private const val FRAMES_TO_OPEN = 2

private val KeyEvent.isEscape get() = type == KeyEventType.KeyDown && key == Key.Escape

/**
 * Whether a copy of the Blocks at [range] means anything: one of an else or end Block alone would mark no section.
 */
internal fun List<BlockDefinition>.canBeCopied(range: IntRange) = range.first != range.last || (this[range.first] != BlockDefinition.Else && this[range.first] != BlockDefinition.End)

/**
 * Remembers the [BlockListState] of the list scrolled by [listState], one of an editor's [lists].
 */
@Composable
internal fun rememberBlockListState(listState: LazyListState, lists: EditorLists): BlockListState {
    val scope = rememberCoroutineScope()
    return remember(listState, scope, lists) { BlockListState(listState, scope, lists) }
}
