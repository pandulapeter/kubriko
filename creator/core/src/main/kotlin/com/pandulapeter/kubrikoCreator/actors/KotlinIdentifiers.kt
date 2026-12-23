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

import com.pandulapeter.kubrikoCreator.actors.KotlinScanner.Companion.isIdentifierPart
import com.pandulapeter.kubrikoCreator.actors.KotlinScanner.Companion.isIdentifierStart

/**
 * Finds and renames the identifiers of Kotlin code written into Kotlin Blocks and Kotlin UI, so that it can follow the
 * renames Blocks follow. It knows Kotlin's comments, strings, and string templates ([KotlinScanner]), not its grammar: a
 * rename changes every matching identifier, a local variable of the same name included.
 */
public object KotlinIdentifiers {

    /**
     * Kotlin's hard keywords, which can't be identifiers.
     */
    public val hardKeywords: Set<String> = setOf(
        "as", "break", "class", "continue", "do", "else", "false", "for", "fun", "if", "in", "interface", "is", "null", "object",
        "package", "return", "super", "this", "throw", "true", "try", "typealias", "typeof", "val", "var", "when", "while",
    )

    /**
     * An identifier in code.
     *
     * @param range Where it is, without the backticks it may be in, but for a keyword's.
     * @param name What it is called; a keyword used as a name has its backticks, since without them it is something else.
     * @param receiver What comes before it and a dot: null if nothing does, the identifier if it is a plain one itself
     *   (`this` included), and an empty string for anything else, such as a call or a longer chain.
     * @param depth How many braces of the code enclose it, those of string templates not counted.
     */
    public data class Occurrence(
        val range: IntRange,
        val name: String,
        val receiver: String?,
        val depth: Int = 0,
    )

    public fun find(code: String): List<KotlinIdentifiers.Occurrence> = Reader(code).read()

    /**
     * [code] with [oldName] renamed to [newName] wherever it has no receiver (or `this`), or, if [receiver] is given,
     * wherever it is a member of that plain identifier, as in `receiver.oldName`.
     */
    internal fun withRenamed(code: String, oldName: String, newName: String, receiver: String? = null, isCallOnly: Boolean = false): String {
        if (oldName == newName || oldName !in code) return code
        val matches = find(code).filter { it.name == oldName && isReachedThrough(it, receiver) && (!isCallOnly || isCall(code, it)) }
        return matches.foldRight(code) { occurrence, renamed -> renamed.replaceRange(occurrence.range, newName) }
    }

    /**
     * Whether [occurrence] has no receiver (or `this`), or, if [receiver] is given, is a member of that plain identifier.
     */
    public fun isReachedThrough(occurrence: Occurrence, receiver: String?): Boolean =
        if (receiver == null) occurrence.receiver == null || occurrence.receiver == THIS else occurrence.receiver == receiver

    /**
     * Whether [occurrence] in [code] is called: an opening parenthesis follows it, after any spaces.
     */
    public fun isCall(code: String, occurrence: Occurrence): Boolean {
        var index = occurrence.range.last + 1
        if (code.getOrNull(index) == '`') index++
        while (code.getOrNull(index)?.isWhitespace() == true) index++
        return code.getOrNull(index) == '('
    }

    private const val THIS = "this"

    /**
     * Reads the identifiers of [code] in the order they are in it.
     */
    private class Reader(private val code: String) {
        private val scanner = KotlinScanner(code)
        private val occurrences = mutableListOf<Occurrence>()
        private var previous: Occurrence? = null
        private var isAfterDot = false
        private var braceDepth = 0

        fun read(): List<Occurrence> {
            var index = 0
            while (index < code.length) index = read(index)
            return occurrences
        }

        /**
         * Reads what is at [index], and returns the index after it.
         */
        private fun read(index: Int): Int {
            when (scanner.kindAt(index) and KotlinScanner.IN_STRING.inv()) {
                KotlinScanner.CODE -> return readCode(index)
                KotlinScanner.NAME -> {
                    val end = code.indexOf('`', index + 1)
                    val name = code.substring(index + 1, end)
                    // A keyword is only a name in its backticks.
                    if (name in hardKeywords) add(index..end, "`$name`") else add(index + 1 until end, name)
                    return end + 1
                }
                KotlinScanner.TEMPLATE_NAME -> {
                    val end = identifierEnd(index)
                    occurrences += Occurrence(index until end, code.substring(index, end), receiver = null, braceDepth)
                    return end
                }
                // What a string holds never goes on in the code around it.
                KotlinScanner.TEXT, KotlinScanner.TEMPLATE_START, KotlinScanner.TEMPLATE_END -> forgetPrevious()
            }
            return index + 1
        }

        private fun readCode(index: Int): Int {
            val character = code[index]
            when {
                character.isIdentifierStart() -> {
                    val end = identifierEnd(index)
                    add(index until end, code.substring(index, end))
                    return end
                }
                character.isDigit() -> {
                    var end = index
                    while (code.getOrNull(end)?.isIdentifierPart() == true || (code.getOrNull(end) == '.' && code.getOrNull(end + 1)?.isDigit() == true)) end++
                    previous = null
                    return end
                }
                character.isWhitespace() -> return index + 1
                (character == '.' && code.getOrNull(index + 1) != '.') || code.startsWith("?.", index) -> {
                    isAfterDot = true
                    return index + if (character == '?') 2 else 1
                }
            }
            if (character == '{') braceDepth++
            if (character == '}') braceDepth--
            forgetPrevious()
            return index + if (code.startsWith("..", index)) 2 else 1
        }

        private fun add(range: IntRange, name: String) {
            val receiver = if (isAfterDot) previous?.takeIf { it.receiver == null }?.name.orEmpty() else null
            previous = Occurrence(range, name, receiver, braceDepth).also { occurrences += it }
            isAfterDot = false
        }

        private fun forgetPrevious() {
            previous = null
            isAfterDot = false
        }

        private fun identifierEnd(start: Int): Int {
            var end = start
            while (code.getOrNull(end)?.isIdentifierPart() == true) end++
            return end
        }
    }
}
