/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.code

/**
 * A change to a text: [replacement] in place of what is from [start] to before [end], after which what is from
 * [selectionStart] to before [selectionEnd] of the changed text is selected.
 */
public data class CodeChange(
    val start: Int,
    val end: Int,
    val replacement: String,
    val selectionStart: Int,
    val selectionEnd: Int = selectionStart,
) {
    public fun applyTo(text: String): String = text.replaceRange(start, end, replacement)

    public companion object {

        /**
         * The shortest change making [after] of [before], or null if they are the same.
         */
        public fun between(before: CharSequence, after: CharSequence): CodeChange? {
            val shared = minOf(before.length, after.length)
            var start = 0
            while (start < shared && before[start] == after[start]) start++
            if (start == before.length && start == after.length) return null
            var kept = 0
            while (kept < shared - start && before[before.length - 1 - kept] == after[after.length - 1 - kept]) kept++
            val end = after.length - kept
            return CodeChange(start, before.length - kept, after.substring(start, end), end)
        }
    }
}
