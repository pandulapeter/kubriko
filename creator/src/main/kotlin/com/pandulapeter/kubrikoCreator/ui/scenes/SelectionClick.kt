/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.scenes

import androidx.compose.ui.input.pointer.PointerKeyboardModifiers
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isShiftPressed

/**
 * What a click on a row of a list several rows can be selected in does to the selection.
 */
internal enum class SelectionClick {
    /**
     * Selects the row alone.
     */
    PLAIN,

    /**
     * Adds the row to the selection, or takes it out: Ctrl or Cmd.
     */
    TOGGLE,

    /**
     * Selects the rows from the last selected one to this one: Shift.
     */
    RANGE,

    ;

    companion object {
        fun of(modifiers: PointerKeyboardModifiers): SelectionClick = when {
            modifiers.isShiftPressed -> RANGE
            modifiers.isCtrlPressed || modifiers.isMetaPressed -> TOGGLE
            else -> PLAIN
        }
    }
}

/**
 * The selection a click of [kind] on [clickedId] leaves of [selected], in a list showing [shownIds] in this order. A
 * range starts from the last selected row, which stays the last one, so that a second click with Shift measures from the
 * same row; with that row filtered out, or none, it is the clicked one alone.
 */
internal fun listSelectionOf(selected: List<String>, shownIds: List<String>, clickedId: String, kind: SelectionClick): List<String> = when (kind) {
    SelectionClick.PLAIN -> listOf(clickedId)
    SelectionClick.TOGGLE -> if (clickedId in selected) selected - clickedId else selected + clickedId
    SelectionClick.RANGE -> {
        val from = shownIds.indexOf(selected.lastOrNull())
        val to = shownIds.indexOf(clickedId)
        when {
            from < 0 || to < 0 -> listOf(clickedId)
            from <= to -> shownIds.subList(from, to + 1).reversed()
            else -> shownIds.subList(to, from + 1).toList()
        }
    }
}
