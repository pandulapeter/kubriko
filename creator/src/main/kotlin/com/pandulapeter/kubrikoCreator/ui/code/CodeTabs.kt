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
    private val places = HashMap<String, Place>()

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
     * Follows the file at [path] as it was read, saving what is typed into it through [onSave], which is told where the file is
     * by then ([move]).
     */
    fun onRead(path: String, text: String, onSave: (path: String, text: String, known: String?, onResult: (isSaved: Boolean) -> Unit) -> Unit) {
        states[path]?.onRead(text) ?: run {
            val place = Place(path).also { places[path] = it }
            states[path] = CodeEditorState(text) { typed, known, onResult -> onSave(place.path, typed, known, onResult) }
        }
    }

    /**
     * Has the tab of the file at [path] go on with it at [newPath], where it was moved, with everything typed into it.
     */
    fun move(path: String, newPath: String) {
        if (path !in openPaths || path == newPath) return
        close(newPath)
        openPaths[openPaths.indexOf(path)] = newPath
        states.remove(path)?.let { states[newPath] = it }
        places.remove(path)?.let { place -> places[newPath] = place.also { it.path = newPath } }
        if (focusedPath == path) focusedPath = newPath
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
        places.remove(path)
        return openPaths.getOrNull(index.coerceIn(0, maxOf(0, openPaths.lastIndex)))
    }

    /**
     * Where a file that was opened is now, for a save asked for since.
     */
    private class Place(var path: String)
}
