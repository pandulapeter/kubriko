/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.story

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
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
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.ui.ListFocus
import com.pandulapeter.kubrikoCreator.ui.ListShortcut
import com.pandulapeter.kubrikoCreator.ui.components.RightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.isMenuKey

/**
 * What the keys and the menus do in the outline of the storylines, where the keys are always at the row selected.
 */
@Stable
internal class StoryOutlineState {
    /**
     * The [rows] shown, of which the one at [selected] is lit up, and what can be done with them.
     */
    class Shown(
        val rows: List<StoryRow>,
        val selected: StoryPlace,
        val onSelected: (StoryPlace) -> Unit,
        val onOpen: (StoryRow) -> Unit,
        val actions: StoryActions,
    ) {
        val storylines get() = rows.filter { it.beat == null }.map { it.storyline }
    }

    val focus = ListFocus()

    /**
     * The key of the row whose name is being typed, if any.
     */
    var renamedKey by mutableStateOf<String?>(null)
        private set

    /**
     * The beat just added, which is named once it is shown.
     */
    private var added: StoryPlace? = null
    private var shown: Shown? = null
    private val menus = HashMap<String, RightClickMenuState>()

    fun follow(shown: Shown) {
        this.shown = shown
        shown.rows.firstOrNull { it.place == added }?.let { row ->
            renamedKey = row.key
            added = null
        }
        if (shown.rows.none { it.key == renamedKey }) renamedKey = null
    }

    /**
     * Keeps the [menu] of the row of [key] for the keys, or forgets it for null.
     */
    fun register(key: String, menu: RightClickMenuState?) {
        if (menu == null) menus.remove(key) else menus[key] = menu
    }

    fun onClicked(row: StoryRow) {
        shown?.onSelected?.invoke(row.place)
        focus.take()
    }

    fun open(row: StoryRow) {
        shown?.onOpen?.invoke(row)
    }

    /**
     * Adds a beat after the one [row] shows, or at the end of the storyline it shows, and selects it for its name to be typed.
     */
    fun addBeat(row: StoryRow) {
        val shown = shown ?: return
        shown.actions.addBeat(row.storyline, index = row.beatIndex ?: row.storyline.beats.lastIndex, shown.storylines) { beat ->
            val place = StoryPlace(row.storyline.name, beat)
            added = place
            shown.onSelected(place)
        }
    }

    /**
     * Opens the name of [row] for typing, and selects it, for the keys to be there afterwards.
     */
    fun startRenaming(row: StoryRow) {
        shown?.onSelected?.invoke(row.place)
        renamedKey = row.key
    }

    /**
     * Calls what [row] shows [newName], or returns why it can't be.
     */
    fun rename(row: StoryRow, newName: String): Rejection? {
        val shown = shown ?: return null
        val rejection = shown.actions.rename(row, newName)
        if (rejection == null) {
            val place = row.renamedTo(newName)
            if (row.isHolding(shown.selected)) shown.onSelected(if (row.beat == null) place.copy(beat = shown.selected.beat) else place)
            finishRenaming()
        }
        return rejection
    }

    /**
     * Closes the name being typed, giving the keys back to the rows.
     */
    fun finishRenaming() {
        focus.take()
        renamedKey = null
    }

    /**
     * Does what [shortcut] asks of what [row] shows, returning whether it means anything there.
     */
    fun act(shortcut: ListShortcut, row: StoryRow): Boolean {
        val shown = shown ?: return false
        when (shortcut) {
            ListShortcut.MOVE_UP -> shown.actions.moveBeat(row.storyline, row.beatIndex ?: return false, by = -1)
            ListShortcut.MOVE_DOWN -> shown.actions.moveBeat(row.storyline, row.beatIndex ?: return false, by = 1)
            ListShortcut.REMOVE -> {
                val wasSelected = row.place == shown.selected
                shown.actions.delete(row) { if (wasSelected) shown.onSelected(row.placeOnceDeleted()) }
            }
            else -> return false
        }
        return true
    }

    /**
     * Takes the keys pressed while the outline holds the focus, returning whether [event] was one of them.
     */
    fun onKeyEvent(event: KeyEvent): Boolean {
        val shown = shown ?: return false
        if (!focus.isHeld || event.type != KeyEventType.KeyDown) return false
        val index = shown.rows.indexOfFirst { it.place == shown.selected }
        val row = shown.rows.getOrNull(index) ?: return false
        if (event.isMenuKey) {
            menus[row.key]?.openByKey()
            return true
        }
        ListShortcut.of(event)?.let { return act(it, row) }
        if (event.isCtrlPressed || event.isMetaPressed || event.isAltPressed || event.isShiftPressed) return false
        // Two beats of one name, which only a file written by hand has, are one place, passed as one.
        val target = when (event.key) {
            Key.DirectionUp -> shown.rows.take(index).lastOrNull { it.place != row.place }
            Key.DirectionDown -> shown.rows.drop(index + 1).firstOrNull { it.place != row.place }
            Key.MoveHome -> shown.rows.first()
            Key.MoveEnd -> shown.rows.last()
            Key.Enter, Key.NumPadEnter -> {
                shown.onOpen(row)
                return true
            }
            Key.F2 -> {
                startRenaming(row)
                return true
            }
            else -> return false
        }
        if (target != null) shown.onSelected(target.place)
        return true
    }
}
