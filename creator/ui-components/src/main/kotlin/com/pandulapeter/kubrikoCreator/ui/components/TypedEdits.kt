/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.components

/**
 * Whether the edit being reported right now was typed into a field, for a change that merges with the ones before it only
 * while it is typed, where each choice from a menu or flip of a switch is a step of its own to undo.
 *
 * [isTyping] holds only while a field's `onValueChange` runs, so it is read by whatever that calls directly: a change
 * reported later (from an effect, a coroutine, or after a delay) reads as a choice. Used on the main thread.
 */
public object TypedEdits {
    private var edit: TypedEdit? = null

    /**
     * What is typed into the field that is reporting it, or null while none is.
     */
    public val current: TypedEdit? get() = edit

    /**
     * Whether a field is reporting what was typed into it.
     */
    public val isTyping: Boolean get() = edit != null

    /**
     * Runs [report], which reports an edit typed into a field that holds [text] now, and returns what it does.
     *
     * @param field What tells the field apart from others for as long as it is shown.
     */
    public fun <T> typing(text: String = "", field: Any? = null, report: () -> T): T {
        val outer = edit
        edit = TypedEdit(text, field)
        try {
            return report()
        } finally {
            edit = outer
        }
    }
}

/**
 * All a field ([field]) holds now that something was typed into it ([text]), the way it was typed.
 */
public class TypedEdit internal constructor(public val text: String, public val field: Any?)
