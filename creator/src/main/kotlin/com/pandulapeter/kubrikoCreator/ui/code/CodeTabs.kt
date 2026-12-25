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

import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateMapOf

/**
 * The files open in the code editor, in the order they were opened, which stay open while the center shows something else.
 */
internal class CodeTabs {
    private val openPaths = mutableStateListOf<String>()
    private val states = mutableStateMapOf<String, CodeEditorState>()

    /**
     * The open files, by their paths from the project's root.
     */
    val paths: List<String> get() = openPaths

    /**
     * The file whose editor has the focus, which the search shortcut finds in.
     */
    var focusedPath: String? = null

    /**
     * Opens the find bar of the file being edited, looking for what is selected in it.
     *
     * @return Whether one is.
     */
    fun find(): Boolean {
        val state = focusedPath?.let(::stateOf) ?: return false
        state.find.open(state.draft.text.substring(state.draft.selection.min, state.draft.selection.max))
        return true
    }

    /**
     * What the file at [path] is edited in, or null until it was read.
     */
    fun stateOf(path: String): CodeEditorState? = states[path]

    fun open(path: String) {
        if (path !in openPaths) openPaths += path
    }

    /**
     * Follows the file at [path] as it was read, saving what is typed into it through [onSave].
     */
    fun onRead(path: String, text: String, onSave: CodeSaving) {
        states[path]?.onRead(text) ?: run { states[path] = CodeEditorState(text, onSave) }
    }

    /**
     * Forgets the file at [path].
     *
     * @return The one to show in its place, which was next to it, if any is left.
     */
    fun close(path: String): String? {
        val index = openPaths.indexOf(path)
        openPaths.remove(path)
        states.remove(path)
        return openPaths.getOrNull(index.coerceIn(0, maxOf(0, openPaths.lastIndex)))
    }
}
