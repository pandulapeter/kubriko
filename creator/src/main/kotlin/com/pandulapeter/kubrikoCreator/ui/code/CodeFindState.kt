/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.code

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextRange
import com.pandulapeter.kubrikoCreator.code.CodeSearch
import com.pandulapeter.kubrikoCreator.ui.FocusRequest

/**
 * What the find bar of a file looks for.
 */
internal class CodeFindState {
    var isOpen by mutableStateOf(false)
        private set
    var query by mutableStateOf("")
    var replacement by mutableStateOf("")
    var isCaseSensitive by mutableStateOf(false)
    val focus = FocusRequest()

    /**
     * Opens the bar on its field, looking for [selected] if that is a part of one line.
     */
    fun open(selected: String) {
        if (selected.isNotEmpty() && '\n' !in selected) query = selected
        isOpen = true
        focus.request()
    }

    fun close() {
        isOpen = false
    }

    /**
     * Where what is looked for is in [text], nowhere while the bar is closed.
     */
    fun matchesIn(text: String): List<IntRange> = if (isOpen) CodeSearch.matchesOf(text, query, isCaseSensitive) else emptyList()
}

/**
 * The index of the match to go to from [selection]: the one that starts at it or after it, unless that is selected already, or
 * the one before it for [isBackwards], going around at the ends, or null if there is none.
 */
internal fun List<IntRange>.nextMatch(selection: TextRange, isBackwards: Boolean): Int? = when {
    isEmpty() -> null
    isBackwards -> indexOfLast { it.first < selection.min }.takeIf { it >= 0 } ?: lastIndex
    else -> indexOfFirst { it.first >= selection.min && !it.isSelected(selection) }.takeIf { it >= 0 } ?: 0
}

/**
 * Whether [selection] is exactly this match.
 */
internal fun IntRange.isSelected(selection: TextRange): Boolean = first == selection.min && last + 1 == selection.max
