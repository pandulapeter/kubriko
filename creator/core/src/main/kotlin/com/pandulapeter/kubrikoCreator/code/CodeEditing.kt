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
 * What the code editor's keys do to a text with `\n` line breaks, in which what is from `start` to before `end` is selected.
 */
public object CodeEditing {
    private const val DEFAULT_INDENTATION = 4

    /**
     * One level of indentation as most of [text] has it: a tab, or as many spaces as its lines are usually further in than the
     * one before them.
     */
    public fun indentationOf(text: String): String {
        var tabs = 0
        var spaces = 0
        var previous = 0
        val steps = IntArray(MAXIMUM_INDENTATION + 1)
        text.lineSequence().filter { it.isNotBlank() }.forEach { line ->
            if (line[0] == '\t') tabs++
            val width = line.length - line.trimStart(' ').length
            if (width > 0) spaces++
            if (width - previous in 2..MAXIMUM_INDENTATION) steps[width - previous]++
            previous = width
        }
        if (tabs > spaces) return "\t"
        val best = steps.indices.maxBy { steps[it] }
        return " ".repeat(if (steps[best] == 0) DEFAULT_INDENTATION else best)
    }

    /**
     * A line break in place of the selection, followed by the indentation of the line, one level further in after an opening
     * bracket or an arrow, whose closing bracket goes to a line of its own.
     */
    public fun lineBreak(text: String, start: Int, end: Int, indentation: String): CodeChange {
        val lineStart = lineStartOf(text, start)
        val current = indentationAt(text, lineStart).take(start - lineStart)
        val before = text.substring(lineStart, start).trimEnd()
        val isOpening = before.isNotEmpty() && (before.last() in OPENING || before.endsWith("->"))
        val inner = if (isOpening) current + indentation else current
        val isClosing = isOpening && end < text.length && before.last() in OPENING && text[end] == CLOSING[OPENING.indexOf(before.last())]
        val caret = start + 1 + inner.length
        return CodeChange(start, end, "\n" + inner + (if (isClosing) "\n" + current else ""), caret)
    }

    /**
     * A tab pressed: one level of indentation at the caret, up to the next level of it, or for every line selected.
     */
    public fun indent(text: String, start: Int, end: Int, indentation: String): CodeChange {
        if ('\n' in text.substring(start, end)) return changeLines(text, start, end) { line -> if (line.isBlank()) line else indentation + line }
        val column = start - lineStartOf(text, start)
        val added = if (indentation == "\t") indentation else " ".repeat(indentation.length - column % indentation.length)
        return CodeChange(start, end, added, start + added.length)
    }

    /**
     * The line, or every line selected, one level less indented.
     */
    public fun unindent(text: String, start: Int, end: Int, indentation: String): CodeChange = changeLines(text, start, end) { line ->
        if (line.startsWith('\t')) line.drop(1) else line.drop(line.take(indentation.length).takeWhile { it == ' ' }.length)
    }

    /**
     * The line, or every line selected, turned into comments starting with [lineComment], or back if all of them are.
     */
    public fun toggleComment(text: String, start: Int, end: Int, lineComment: String): CodeChange {
        val lines = text.substring(lineStartOf(text, start), lineEndOf(text, lastSelected(text, start, end))).split('\n').filter { it.isNotBlank() }
        if (lines.isEmpty()) return CodeChange(start, start, "", start, end)
        if (lines.all { it.trimStart().startsWith(lineComment) }) {
            return changeLines(text, start, end) { line ->
                val at = line.length - line.trimStart().length
                if (line.isBlank()) line else line.take(at) + line.drop(at + lineComment.length).removePrefix(" ")
            }
        }
        val column = lines.minOf { it.length - it.trimStart().length }
        return changeLines(text, start, end) { line -> if (line.isBlank()) line else line.take(column) + lineComment + " " + line.drop(column) }
    }

    /**
     * The line of the closing bracket just typed at [index] as far in as the line its opening one is in, or null when that takes
     * no change, or something else is before the bracket.
     */
    public fun unindentForClosing(text: String, index: Int): CodeChange? {
        if (text[index] !in CLOSING) return null
        val lineStart = lineStartOf(text, index)
        val current = text.substring(lineStart, index)
        if (current.isEmpty() || current.isNotBlank()) return null
        val opened = openingLineOf(text, index) ?: return null
        val target = indentationAt(text, opened)
        return if (target.length >= current.length) null else CodeChange(lineStart, index, target, lineStart + target.length + 1)
    }

    /**
     * Where the line starts that has the bracket the one at [index] closes, or null if none does. Brackets in comments and
     * strings count too, which at worst leaves the indentation as it was.
     */
    private fun openingLineOf(text: String, index: Int): Int? {
        val closing = text[index]
        val opening = OPENING[CLOSING.indexOf(closing)]
        var depth = 0
        for (at in index - 1 downTo 0) {
            if (text[at] == closing) depth++
            if (text[at] == opening && depth-- == 0) return lineStartOf(text, at)
        }
        return null
    }

    /**
     * Makes each line the selection touches what [change] makes of it, keeping what is selected selected.
     */
    private inline fun changeLines(text: String, start: Int, end: Int, change: (String) -> String): CodeChange {
        val from = lineStartOf(text, start)
        val to = lineEndOf(text, lastSelected(text, start, end))
        val lines = text.substring(from, to).split('\n')
        val changed = lines.map(change)
        val firstMoved = changed.first().length - lines.first().length
        val replacement = changed.joinToString("\n")
        val newStart = (start + firstMoved).coerceAtLeast(from)
        return CodeChange(from, to, replacement, newStart, (end + replacement.length - (to - from)).coerceAtLeast(newStart))
    }

    /**
     * The last place of the selection: one ending right after a line break doesn't touch the line after it.
     */
    private fun lastSelected(text: String, start: Int, end: Int) = if (end > start && text[end - 1] == '\n') end - 1 else end

    private fun lineStartOf(text: String, index: Int) = if (index == 0) 0 else text.lastIndexOf('\n', index - 1) + 1

    private fun lineEndOf(text: String, index: Int) = text.indexOf('\n', index).takeIf { it >= 0 } ?: text.length

    private fun indentationAt(text: String, lineStart: Int): String {
        var end = lineStart
        while (end < text.length && (text[end] == ' ' || text[end] == '\t')) end++
        return text.substring(lineStart, end)
    }

    private const val MAXIMUM_INDENTATION = 8
    private const val OPENING = "{(["
    private const val CLOSING = "})]"
}
