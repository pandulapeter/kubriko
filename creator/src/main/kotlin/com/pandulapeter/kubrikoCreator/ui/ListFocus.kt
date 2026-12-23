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

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/**
 * The focus of a list that holds it for all of its rows ([listFocus]), as one Tab stop.
 */
@Stable
internal class ListFocus {
    internal val requester = FocusRequester()

    /**
     * Whether the list is on the screen, which it isn't while another tab of a narrow window is shown.
     */
    internal var isShown = false

    /**
     * Whether the list itself holds the focus, rather than a field or a button in one of its rows. The keys act on the list
     * only then, so that whatever is typed into a field stays the field's.
     */
    var isHeld by mutableStateOf(false)
        internal set

    /**
     * Gives the list the focus, returning whether it is there to take it.
     */
    fun take(): Boolean {
        if (isShown) requester.requestFocus()
        return isShown
    }
}

/**
 * Makes the list hold [focus] for all of its rows, and gives [onKey] the keys pressed in it and those the fields in its
 * rows leave; [ListFocus.isHeld] tells them apart.
 */
@Composable
internal fun Modifier.listFocus(focus: ListFocus, onKey: (KeyEvent) -> Boolean): Modifier {
    DisposableEffect(focus) {
        focus.isShown = true
        onDispose {
            focus.isShown = false
            focus.isHeld = false
        }
    }
    return focusRequester(focus.requester)
        .onFocusChanged { focus.isHeld = it.isFocused }
        .onKeyEvent(onKey)
        .focusable()
}

/**
 * Says [description] to screen readers when they reach a list that holds the focus while it has no rows to name, or nothing for
 * null.
 */
internal fun Modifier.emptyListDescription(description: String?): Modifier = if (description == null) this else semantics { contentDescription = description }
