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
    private var depth = 0

    /**
     * Whether a field is reporting what was typed into it.
     */
    public val isTyping: Boolean get() = depth > 0

    /**
     * Runs [report], which reports an edit typed into a field, and returns what it does.
     */
    public fun <T> typing(report: () -> T): T {
        depth++
        try {
            return report()
        } finally {
            depth--
        }
    }
}
