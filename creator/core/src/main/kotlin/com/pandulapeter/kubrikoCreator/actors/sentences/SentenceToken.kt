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
 * A word, value, or symbol of a sentence.
 *
 * @param text As it is matched: a word with a plain apostrophe, or a quoted text without its quotes and escapes.
 * @param start Where it starts in the line, for a text typed without quotes.
 * @param end Where it ends in the line.
 * @param isUnclosedQuote Whether it is a quoted text that the line ends in without closing it.
 */
internal data class SentenceToken(
    val kind: Kind,
    val text: String,
    val start: Int,
    val end: Int,
    val isUnclosedQuote: Boolean = false,
) {
    enum class Kind { WORD, NUMBER, COLOR, QUOTED, SYMBOL }

    fun isAs(other: SentenceToken) = kind == other.kind && text.equals(other.text, ignoreCase = true)

    companion object {
        private val pattern = Regex(
            listOf(
                "“(?:\\\\.|[^”\\\\]++)*+(?:”|$)",
                "\"(?:\\\\.|[^\"\\\\]++)*+(?:\"|$)",
                "#[0-9A-Fa-f]+",
                "-?[0-9]+(?:\\.[0-9]+)?(?:[eE][+-]?[0-9]+)?",
                "[\\p{L}_][\\p{L}\\p{N}_]*(?:['’][\\p{L}]+)*",
                "<=|>=|!=|==",
                "\\S",
            ).joinToString("|") { "($it)" },
        )

        fun of(line: String): List<SentenceToken> = pattern.findAll(line).map { match ->
            val text = match.value
            val kind = when {
                match.groups[1] != null || match.groups[2] != null -> Kind.QUOTED
                match.groups[3] != null -> Kind.COLOR
                match.groups[4] != null -> Kind.NUMBER
                match.groups[5] != null -> Kind.WORD
                else -> Kind.SYMBOL
            }
            val read = when (kind) {
                Kind.QUOTED -> QuotedText.unescape(text.drop(1).let { if (isClosed(text)) it.dropLast(1) else it })
                Kind.WORD -> text.replace('’', '\'')
                else -> text
            }
            SentenceToken(kind, read, match.range.first, match.range.last + 1, isUnclosedQuote = kind == Kind.QUOTED && !isClosed(text))
        }.toList()

        /**
         * Whether a quoted [text] ends with its closing quote, rather than with the line, or with one that is escaped.
         */
        private fun isClosed(text: String) = text.length > 1 && text.last() in "”\"" && text.dropLast(1).takeLastWhile { it == '\\' }.length % 2 == 0
    }
}
