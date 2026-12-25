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

import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.store.KotlinSource
import com.pandulapeter.kubrikoCreator.actors.store.KotlinWordReader

/**
 * Finds what is typed into the code editor's find bar, and where a file declares something.
 */
public object CodeSearch {

    /**
     * Where [query] is in [text], in order, none overlapping another; nothing for an empty one.
     */
    public fun matchesOf(text: String, query: String, isCaseSensitive: Boolean = false): List<IntRange> {
        if (query.isEmpty()) return emptyList()
        return generateSequence(text.indexOf(query, ignoreCase = !isCaseSensitive).takeIf { it >= 0 }) { last ->
            text.indexOf(query, last + query.length, ignoreCase = !isCaseSensitive).takeIf { it >= 0 }
        }.map { it until it + query.length }.toList()
    }

    /**
     * The line, counted from 1, of [text] declaring the Kotlin function or property called [name], or null if none does.
     */
    public fun lineDeclaring(text: String, name: String): Int? =
        lineOf(text, Regex("(?mU)\\b(?:fun\\b[^\\n(=]*?|va[lr]\\b[^\\n(=:]*?)\\b" + Regex.escape(name) + "\\b(?=`?\\s*(?:[(:=]|by\\b|$))"))

    /**
     * The line, counted from 1, of [text] declaring the Kotlin class, interface, or object called [name], or null if none does.
     */
    public fun lineDeclaringType(text: String, name: String): Int? = lineOf(text, Regex("(?U)\\b(?:class|interface|object)\\s+" + Regex.escape(name) + "\\b"))

    /**
     * The line, counted from 1, of [text] declaring [word], whatever else there is called as it is, or null if none does.
     */
    public fun lineOf(text: String, word: KotlinWord): Int? {
        val source = KotlinSource(text)
        return KotlinWordReader.placeOf(source, word)?.let { lineAt(text, it) }
    }

    /**
     * The line of the first match of [declaration] in [text] outside its comments and strings.
     */
    private fun lineOf(text: String, declaration: Regex): Int? = declaration.find(KotlinSource(text).code)?.let { lineAt(text, it.range.first) }

    private fun lineAt(text: String, index: Int): Int = text.substring(0, index).count { it == '\n' } + 1

    /**
     * [text] with [replacement] in place of each of [matches].
     */
    public fun replaceAll(text: String, matches: List<IntRange>, replacement: String): String = buildString {
        var copied = 0
        matches.forEach { match ->
            append(text, copied, match.first)
            append(replacement)
            copied = match.last + 1
        }
        append(text, copied, text.length)
    }
}
