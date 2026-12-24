/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.sentences

/**
 * A text in quotes on a single line, whatever is in it, so that a sentence holding one can be read back.
 */
internal object QuotedText {

    fun escape(text: String): String = buildString {
        text.forEach { character ->
            when (character) {
                '\\' -> append("\\\\")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '”' -> append("\\”")
                else -> append(character)
            }
        }
    }

    fun unescape(text: String): String = buildString {
        var index = 0
        while (index < text.length) {
            val next = text.getOrNull(index + 1)
            if (text[index] == '\\' && next != null) {
                append(if (next == 'n') '\n' else if (next == 'r') '\r' else next)
                index += 2
            } else {
                append(text[index++])
            }
        }
    }
}
