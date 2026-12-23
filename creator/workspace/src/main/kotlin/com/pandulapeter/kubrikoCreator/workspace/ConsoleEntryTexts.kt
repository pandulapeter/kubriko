/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.console.TerminalText

/**
 * As much of a text as the console keeps: a game printing megabytes without a line break would otherwise freeze the
 * console, which lays every entry in view out whole.
 */
internal const val MAXIMUM_CONSOLE_TEXT_LENGTH = 10_000

/**
 * As much of a text as an action's own copy of what it printed keeps, which the AI reads and nothing lays out.
 */
internal const val MAXIMUM_RECORDED_TEXT_LENGTH = 100_000

/**
 * This entry as plain text, itself unless its texts have to change: without the colors and the other escape sequences meant
 * for a terminal. A carriage return writes over its line only in the output of a build, which shows its progress so; anywhere
 * else it breaks the line.
 */
internal fun ConsoleEntry.asPlainText(): ConsoleEntry = withTexts { text ->
    when {
        text.none { it == '\u001B' || it == '\r' || it == '\u0007' } -> text
        this is ConsoleEntry.BuildOutput -> TerminalText.of(text.trimEnd('\r')).text
        else -> TerminalText.of(text.trimEnd('\r').replace("\r\n", "\n").replace('\r', '\n')).text
    }
}

/**
 * This entry with the middle left out of its texts longer than [maximumLength], itself when there are none: a long text says
 * what it is about at its start, and what came of it at its end.
 */
internal fun ConsoleEntry.shortenedTo(maximumLength: Int): ConsoleEntry = withTexts { shortened(it, maximumLength) }

private fun ConsoleEntry.withTexts(change: (String) -> String): ConsoleEntry = when (this) {
    is ConsoleEntry.Status -> arguments.map(change).let { if (it == arguments) this else copy(arguments = it) }
    is ConsoleEntry.Problem -> change(message).let { if (it === message) this else copy(message = it) }
    is ConsoleEntry.BuildOutput -> change(line).let { if (it === line) this else copy(line = it) }
    is ConsoleEntry.Log -> change(message).let { if (it === message) this else copy(message = it) }
    is ConsoleEntry.SessionFailure -> change(message).let { if (it === message) this else copy(message = it) }
}

/**
 * The start and the end of [text], cut at line breaks where that leaves most of them, and never between the two halves of a
 * character outside the basic plane, such as an emoji.
 */
private fun shortened(text: String, maximumLength: Int): String {
    if (text.length <= maximumLength) return text
    val half = maximumLength / 2
    val lastBreak = text.lastIndexOf('\n', half)
    val firstBreak = text.indexOf('\n', text.length - half - 1)
    if (lastBreak > half / 2 && firstBreak in 0..<text.length - half / 2) return text.substring(0, lastBreak) + "\n…\n" + text.substring(firstBreak + 1)
    val start = if (text[half - 1].isHighSurrogate()) half - 1 else half
    val end = text.length - half
    return text.substring(0, start) + "…" + text.substring(if (text[end].isLowSurrogate()) end + 1 else end)
}
