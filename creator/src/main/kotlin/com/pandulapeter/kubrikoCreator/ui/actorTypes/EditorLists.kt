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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import com.pandulapeter.kubrikoCreator.ui.ListFocus
import com.pandulapeter.kubrikoCreator.ui.LocalTextClipboard

/**
 * The type editor's lists of Events and of the shown one's Blocks, so that Right and Left lead from one to the other, and the
 * [clipboard] both copy to and paste from.
 */
internal class EditorLists(val clipboard: EditorClipboard) {
    private var events: ListFocus? = null
    private var blocks: ListFocus? = null

    /**
     * Gives the focus to the Events, returning whether they are shown.
     */
    fun enterEvents() = events?.take() == true

    /**
     * Gives the focus to the Blocks, returning whether they are shown.
     */
    fun enterBlocks() = blocks?.take() == true

    /**
     * Makes [focus] the Events' while this is shown.
     */
    @Composable
    fun Events(focus: ListFocus) = DisposableEffect(focus) {
        events = focus
        onDispose { if (events === focus) events = null }
    }

    /**
     * Makes [focus] the Blocks' while this is shown.
     */
    @Composable
    fun Blocks(focus: ListFocus) = DisposableEffect(focus) {
        blocks = focus
        onDispose { if (blocks === focus) blocks = null }
    }
}

/**
 * Remembers the [EditorLists] of an editor.
 */
@Composable
internal fun rememberEditorLists(): EditorLists {
    val clipboard = LocalTextClipboard.current
    return remember(clipboard) { EditorLists(EditorClipboard(clipboard)) }
}
