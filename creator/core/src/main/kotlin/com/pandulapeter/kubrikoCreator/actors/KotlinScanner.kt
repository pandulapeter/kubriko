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
 * Tells what each character of a Kotlin file belongs to ([kindAt]), as Kotlin does: comments hold other comments, and the
 * `${…}` of a string holds code with strings of its own. The one place in Creator that knows this, which [KotlinText] and
 * [KotlinIdentifiers] read.
 *
 * In a file someone is still typing, a comment or a string of several lines that never ends takes only the line it starts
 * on, so that what is declared after it is still found.
 *
 * It takes time in proportion to the text, whatever that holds: it nests on a stack of its own, and once something turned
 * out never to end, it remembers what follows each place it went past ([ScanMemory]).
 *
 * @param isGroovy Whether [text] is a Groovy file, whose strings may be in single quotes, and whose comments hold no others.
 */
internal class KotlinScanner(private val text: String, private val isGroovy: Boolean = false) {
    private val kinds = ByteArray(text.length)
    private var modes = IntArray(INITIAL_DEPTH)
    private var depth = 0
    private var memory: ScanMemory? = null

    /**
     * How many characters were looked at, one looked at again counted again.
     */
    var steps = 0L
        private set

    /**
     * Whether a comment or string never ends.
     */
    val isUnfinished: Boolean

    init {
        var index = 0
        while (index < text.length) index = scanAt(index)
        isUnfinished = memory != null
        memory = null
    }

    /**
     * What the character at [index] belongs to, one of the kinds below, with [IN_STRING] added in a string's template.
     */
    fun kindAt(index: Int): Int = kinds[index].toInt()

    /**
     * The text with each character [isBlank] accepts by its kind turned into a space, but for the line breaks.
     */
    fun blanked(isBlank: (Int) -> Boolean): String {
        val result = text.toCharArray()
        for (index in result.indices) if (result[index] != '\n' && isBlank(kindAt(index))) result[index] = ' '
        return result.concatToString()
    }

    /**
     * Reads what starts at [index], in no comment or string, and returns the index after it.
     */
    private fun scanAt(index: Int): Int {
        steps++
        val mode = modeOpenedAt(index)
        if (mode == NONE) return afterCode(index)
        val known = memory
        val end = endOf(index, mode, known)
        if (end == ScanMemory.NEVER) {
            if (known == null) memory = ScanMemory(text.length, MODE_COUNT)
            return afterUnfinished(index, mode)
        }
        // What was remembered was skipped, and may have been read as something else since.
        if (known != null) endOf(index, mode, memory = null)
        return end
    }

    /**
     * The index after the comment or string of [openedMode] starting at [start], or [ScanMemory.NEVER].
     */
    private fun endOf(start: Int, openedMode: Int, memory: ScanMemory?): Int {
        depth = 0
        var index = open(start, openedMode, memory)
        while (index < text.length) {
            steps++
            val mode = modes[depth - 1]
            val end = memory?.endFrom(index, mode) ?: ScanMemory.UNKNOWN
            index = when (end) {
                ScanMemory.UNKNOWN -> step(index, mode, memory)
                ScanMemory.NEVER -> end
                else -> close(end, memory)
            }
            if (index == ScanMemory.NEVER) break
            if (depth == 0) return index
        }
        memory?.closeAll()
        depth = 0
        return ScanMemory.NEVER
    }

    private fun step(index: Int, mode: Int, memory: ScanMemory?): Int = when (mode) {
        COMMENT_MODE -> when {
            !isGroovy && text.startsWith("/*", index) -> open(index, COMMENT_MODE, memory)
            text.startsWith("*/", index) -> close(mark(COMMENT, index, index + 2), memory)
            else -> mark(COMMENT, index, index + 1)
        }
        CODE_MODE -> {
            val opened = modeOpenedAt(index)
            when {
                opened != NONE -> open(index, opened, memory)
                text[index] == '{' -> push(CODE_MODE, mark(CODE, index, index + 1), memory)
                text[index] == '}' -> close(mark(if (modes[depth - 2] == CODE_MODE) CODE else TEMPLATE_END, index, index + 1), memory)
                else -> afterCode(index)
            }
        }
        else -> stepInString(index, mode, memory)
    }

    private fun stepInString(index: Int, mode: Int, memory: ScanMemory?): Int {
        val isRaw = isOfSeveralLines(mode)
        val character = text[index]
        return when {
            isRaw && isTripleQuote(index, quoteOf(mode)) -> {
                var end = index + 3
                while (text.getOrNull(end) == quoteOf(mode)) end++
                close(mark(TEXT, index, end), memory)
            }
            !isRaw && character == quoteOf(mode) -> close(mark(TEXT, index, index + 1), memory)
            !isRaw && character == '\n' -> ScanMemory.NEVER
            (!isRaw || isGroovy) && character == '\\' && text.getOrNull(index + 1) != '\n' -> mark(TEXT, index, minOf(index + 2, text.length))
            character == '$' && mode >= PLAIN_MODE -> {
                val end = afterDollarSigns(index, mode)
                val isTemplate = text[end - 1] == '$' && end - index >= templateSignsOf(mode) && text.getOrNull(end) == '{'
                if (isTemplate) push(CODE_MODE, mark(TEMPLATE_START, end, end + 1), memory) else end
            }
            else -> mark(TEXT, index, index + 1)
        }
    }

    /**
     * The index after the dollar signs at [index] of a string of [mode], and after the name they are followed by, if they make
     * a template of it.
     */
    private fun afterDollarSigns(index: Int, mode: Int): Int {
        var end = index
        while (text.getOrNull(end) == '$') end++
        mark(TEXT, index, end)
        if (end - index < templateSignsOf(mode) || text.getOrNull(end)?.isIdentifierStart() != true) return end
        var nameEnd = end
        while (text.getOrNull(nameEnd)?.isIdentifierPart() == true) nameEnd++
        return mark(TEMPLATE_NAME, end, nameEnd)
    }

    /**
     * What the comment or string starting at [index] of code is read in, or [NONE] when none does.
     */
    private fun modeOpenedAt(index: Int): Int = when (text[index]) {
        '/' -> if (text.getOrNull(index + 1) == '*') COMMENT_MODE else NONE
        '"' -> (if (isTripleQuote(index, '"')) RAW_MODE else PLAIN_MODE) + templateSignsBefore(index) - 1
        '\'' -> if (!isGroovy) NONE else if (isTripleQuote(index, '\'')) RAW_SINGLE_QUOTED_MODE else SINGLE_QUOTED_MODE
        else -> NONE
    }

    /**
     * How many dollar signs start a template of the string at [index]: as many as are before it. No one writes more than
     * [MAXIMUM_TEMPLATE_SIGNS].
     */
    private fun templateSignsBefore(index: Int): Int {
        var signs = 0
        while (!isGroovy && signs < MAXIMUM_TEMPLATE_SIGNS && text.getOrNull(index - signs - 1) == '$') signs++
        return maxOf(signs, 1)
    }

    /**
     * Reads the code at [index] that no comment of several lines or string starts at: to the end of a line's comment, of a
     * character, or of a name in backticks, or one character.
     */
    private fun afterCode(index: Int): Int {
        val character = text[index]
        return when {
            character == '/' && text.getOrNull(index + 1) == '/' -> mark(COMMENT, index, lineEndOf(index))
            character == '\'' -> {
                val end = index + if (text.getOrNull(index + 1) != '\\') 2 else if (text.getOrNull(index + 2) == 'u') 7 else 3
                val isCharacter = text.getOrNull(end) == '\'' && text[index + 1] != '\'' && (index + 1 until end).none { text[it] == '\n' }
                if (isCharacter) mark(TEXT, index, end + 1) else mark(CODE, index, index + 1)
            }
            character == '`' && !isGroovy -> {
                var end = index + 1
                while (end < text.length && text[end] != '`' && text[end] != '\n') end++
                steps += end - index
                if (text.getOrNull(end) == '`') mark(NAME, index, end + 1) else mark(CODE, index, index + 1)
            }
            else -> mark(CODE, index, index + 1)
        }
    }

    /**
     * The index after the comment or string of [mode] starting at [start] that never ends: after its line, or, for a string of
     * one line whose templates aren't finished, after its next quote on it.
     */
    private fun afterUnfinished(start: Int, mode: Int): Int {
        if (mode == COMMENT_MODE) return mark(COMMENT, start, lineEndOf(start))
        if (isOfSeveralLines(mode)) return mark(TEXT, start, lineEndOf(start))
        var index = mark(TEXT, start, start + 1)
        while (index < text.length && text[index] != '\n') {
            index = when {
                text[index] == quoteOf(mode) -> return mark(TEXT, index, index + 1)
                text[index] == '\\' && text.getOrNull(index + 1) != '\n' -> mark(TEXT, index, minOf(index + 2, text.length))
                text[index] == '$' && mode >= PLAIN_MODE -> afterDollarSigns(index, mode)
                else -> mark(TEXT, index, index + 1)
            }
        }
        return index
    }

    private fun open(index: Int, mode: Int, memory: ScanMemory?): Int {
        val end = index + if (mode == COMMENT_MODE) 2 else if (isOfSeveralLines(mode)) 3 else 1
        push(mode, end, memory)
        return mark(if (mode == COMMENT_MODE) COMMENT else TEXT, index, end)
    }

    private fun push(mode: Int, end: Int, memory: ScanMemory?): Int {
        if (depth == modes.size) modes = modes.copyOf(depth * 2)
        modes[depth++] = mode
        memory?.open()
        return end
    }

    private fun close(end: Int, memory: ScanMemory?): Int {
        depth--
        memory?.close(end)
        return end
    }

    private fun mark(kind: Int, start: Int, end: Int): Int {
        steps += end - start
        val isInString = depth > 1 && modes[0] != COMMENT_MODE
        kinds.fill((if (isInString) kind or IN_STRING else kind).toByte(), start, end)
        return end
    }

    /**
     * Whether a string of [mode] is one that may hold line breaks, between three quotes.
     */
    private fun isOfSeveralLines(mode: Int) = mode == RAW_SINGLE_QUOTED_MODE || mode >= RAW_MODE

    private fun isTripleQuote(index: Int, quote: Char) = text[index] == quote && text.getOrNull(index + 1) == quote && text.getOrNull(index + 2) == quote

    private fun quoteOf(mode: Int) = if (mode >= PLAIN_MODE) '"' else '\''

    private fun templateSignsOf(mode: Int) = (mode - PLAIN_MODE) % MAXIMUM_TEMPLATE_SIGNS + 1

    private fun lineEndOf(index: Int) = text.indexOf('\n', index).let { if (it < 0) text.length else it }

    companion object {
        const val CODE = 0
        const val COMMENT = 1

        /**
         * The text of a string, its quotes included, or a character with its own.
         */
        const val TEXT = 2

        /**
         * A name in backticks, with them.
         */
        const val NAME = 3

        /**
         * The name after a string's dollar sign.
         */
        const val TEMPLATE_NAME = 4

        /**
         * The braces around a template's code.
         */
        const val TEMPLATE_START = 5
        const val TEMPLATE_END = 6

        /**
         * Added to the kind of what is in a string's template.
         */
        const val IN_STRING = 8

        private const val INITIAL_DEPTH = 16
        private const val MAXIMUM_TEMPLATE_SIGNS = 4

        // What the scanner is in the middle of. A string's mode says how many dollar signs start its templates too.
        private const val NONE = -1
        private const val CODE_MODE = 0
        private const val COMMENT_MODE = 1
        private const val SINGLE_QUOTED_MODE = 2
        private const val RAW_SINGLE_QUOTED_MODE = 3
        private const val PLAIN_MODE = 4
        private const val RAW_MODE = PLAIN_MODE + MAXIMUM_TEMPLATE_SIGNS
        private const val MODE_COUNT = RAW_MODE + MAXIMUM_TEMPLATE_SIGNS

        fun Char.isIdentifierStart() = isLetter() || this == '_'

        fun Char.isIdentifierPart() = isLetterOrDigit() || this == '_'
    }
}
