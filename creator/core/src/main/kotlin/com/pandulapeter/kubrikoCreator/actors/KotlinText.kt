/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

/**
 * Tells the code of a Kotlin file from its comments and strings, as Kotlin does: comments hold other comments, and the
 * `${…}` of a string holds code with strings of its own.
 *
 * In a file someone is still typing, a comment or a string of several lines that never ends takes only the line it starts
 * on, so that what is declared after it is still found.
 */
internal object KotlinText {
    private const val RAW_QUOTES = "\"\"\""

    /**
     * [text] with its comments and strings blanked out, each other character being where it was.
     */
    fun codeOf(text: String): String = blanked(text, keepsStrings = false)

    /**
     * [text] with only its comments blanked out, each other character being where it was.
     */
    fun withoutComments(text: String): String = blanked(text, keepsStrings = true)

    private fun blanked(text: String, keepsStrings: Boolean): String {
        val result = StringBuilder(text)
        var index = 0
        while (index < text.length) {
            val end = endOf(text, index) ?: lineEndOf(text, index)
            if (end > index && (text[index] == '/' || (!keepsStrings && text[index] != '`'))) {
                (index until end).forEach { if (text[it] != '\n') result.setCharAt(it, ' ') }
            }
            index = maxOf(end, index + 1)
        }
        return result.toString()
    }

    /**
     * The index after the comment, string, character, or name in backticks starting at [start] in [text], [start] itself when
     * none does, or null when it never ends.
     */
    private fun endOf(text: String, start: Int): Int? = when (text[start]) {
        '/' -> when {
            text.startsWith("//", start) -> lineEndOf(text, start)
            text.startsWith("/*", start) -> commentEndOf(text, start)
            else -> start
        }
        '"' -> stringEndOf(text, start) ?: if (text.startsWith(RAW_QUOTES, start)) null else plainStringEndOf(text, start)
        '\'' -> characterEndOf(text, start) ?: start
        '`' -> text.indexOf('`', start + 1).takeIf { it in start..lineEndOf(text, start) }?.plus(1) ?: start
        else -> start
    }

    private fun lineEndOf(text: String, start: Int) = text.indexOf('\n', start).let { if (it < 0) text.length else it }

    private fun commentEndOf(text: String, start: Int): Int? {
        var depth = 0
        var index = start
        while (index < text.length) {
            when {
                text.startsWith("/*", index) -> depth++
                text.startsWith("*/", index) -> depth--
                else -> {
                    index++
                    continue
                }
            }
            index += 2
            if (depth == 0) return index
        }
        return null
    }

    private fun stringEndOf(text: String, start: Int): Int? {
        val isRaw = text.startsWith(RAW_QUOTES, start)
        // As many dollar signs as are before the string start its templates.
        var dollarSigns = 0
        while (text.getOrNull(start - dollarSigns - 1) == '$') dollarSigns++
        var index = start + if (isRaw) RAW_QUOTES.length else 1
        while (index < text.length) {
            val character = text[index]
            when {
                isRaw && text.startsWith(RAW_QUOTES, index) -> {
                    index += RAW_QUOTES.length
                    while (text.getOrNull(index) == '"') index++
                    return index
                }
                !isRaw && character == '"' -> return index + 1
                !isRaw && character == '\n' -> return null
                !isRaw && character == '\\' && text.getOrNull(index + 1) != '\n' -> index += 2
                character == '$' -> {
                    val signs = index
                    while (text.getOrNull(index) == '$') index++
                    if (index - signs >= dollarSigns.coerceAtLeast(1) && text.getOrNull(index) == '{') index = templateEndOf(text, index + 1) ?: return null
                }
                else -> index++
            }
        }
        return null
    }

    /**
     * The index after the brace closing the template whose code starts at [start], or null when it isn't closed.
     */
    private fun templateEndOf(text: String, start: Int): Int? {
        var depth = 0
        var index = start
        while (index < text.length) {
            when (text[index]) {
                '{' -> depth++
                '}' -> if (depth-- == 0) return index + 1
            }
            val end = if (text[index] == '"') stringEndOf(text, index) else endOf(text, index)
            index = maxOf(end ?: return null, index + 1)
        }
        return null
    }

    /**
     * The index after the string starting at [start], one whose templates aren't finished, taken as plain text: after its next
     * quote on the line, or null without one.
     */
    private fun plainStringEndOf(text: String, start: Int): Int? {
        var index = start + 1
        while (index < text.length && text[index] != '\n') {
            if (text[index] == '"') return index + 1
            index += if (text[index] == '\\' && text.getOrNull(index + 1) != '\n') 2 else 1
        }
        return null
    }

    /**
     * The index after the character literal starting at [start], or null when the quote starts none.
     */
    private fun characterEndOf(text: String, start: Int): Int? {
        val isEscaped = text.getOrNull(start + 1) == '\\'
        val end = if (isEscaped) text.indexOf('\'', start + 3) else start + 2
        return if (end > start && end < lineEndOf(text, start) && text[end] == '\'' && text[start + 1] != '\'') end + 1 else null
    }
}
