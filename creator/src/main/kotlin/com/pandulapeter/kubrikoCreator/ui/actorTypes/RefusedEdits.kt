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

import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import com.pandulapeter.kubrikoCreator.commands.AskedAndRefused

/**
 * What was asked for in a type's editor and wasn't made after all, each kept, with what was typed for it, until it is dismissed.
 */
@Stable
internal class RefusedEdits {
    private val edits = mutableStateListOf<RefusedEdit>()

    /**
     * Those asked for in [area], oldest first.
     */
    fun of(area: EditorArea): List<RefusedEdit> = edits.filter { it.area == area }

    /**
     * Keeps [edit], in the place of the one before it about the same thing: each letter typed is refused on its own.
     */
    fun add(edit: RefusedEdit) {
        edits.removeAll { it.area == edit.area && it.about == edit.about }
        edits += edit
        if (edits.size > MAXIMUM_COUNT) edits.removeAt(0)
    }

    fun dismiss(edit: RefusedEdit) {
        edits.remove(edit)
    }

    private companion object {
        const val MAXIMUM_COUNT = 6
    }
}

/**
 * The part of a type's editor something is asked for in.
 */
internal enum class EditorArea {
    DETAILS,
    EVENTS,
    BLOCKS,
}

/**
 * A change of the type [typeName] asked for in [area] that was [refused].
 *
 * @param about What tells the thing it was to change apart from the others in [area].
 * @param typed What was typed for it, or null if it was only chosen.
 */
internal class RefusedEdit(
    val area: EditorArea,
    val typeName: String,
    val refused: AskedAndRefused,
    val about: Any,
    val typed: String?,
)
