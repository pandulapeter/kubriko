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
 * As much of a line as the console keeps: a game printing megabytes without a line break would otherwise freeze the
 * console, which lays every line in view out whole.
 */
internal const val MAXIMUM_CONSOLE_TEXT_LENGTH = 10_000

/**
 * This line as the console keeps it, itself unless its texts have to change: without the colors and the other escape
 * sequences meant for a terminal, and with what is longer than [MAXIMUM_CONSOLE_TEXT_LENGTH] cut there, ending in an
 * ellipsis.
 */
internal fun ConsoleEntry.asKept(): ConsoleEntry = when (this) {
    is ConsoleEntry.Status -> if (arguments.all { keptTextOf(it) === it }) this else copy(arguments = arguments.map(::keptTextOf))
    is ConsoleEntry.Problem -> keptTextOf(message).let { if (it === message) this else copy(message = it) }
    is ConsoleEntry.BuildOutput -> keptTextOf(line).let { if (it === line) this else copy(line = it) }
    is ConsoleEntry.Log -> keptTextOf(message).let { if (it === message) this else copy(message = it) }
    is ConsoleEntry.SessionFailure -> keptTextOf(message).let { if (it === message) this else copy(message = it) }
}

private fun keptTextOf(text: String): String {
    val isCut = text.length > MAXIMUM_CONSOLE_TEXT_LENGTH
    if (!isCut && text.none { it == '\u001B' || it == '\r' || it == '\u0007' }) return text
    // Never between the two halves of a character outside the basic plane, such as an emoji.
    val end = if (isCut && text[MAXIMUM_CONSOLE_TEXT_LENGTH - 1].isHighSurrogate()) MAXIMUM_CONSOLE_TEXT_LENGTH - 1 else minOf(text.length, MAXIMUM_CONSOLE_TEXT_LENGTH)
    return TerminalText.of(text.substring(0, end).trimEnd('\r')).text + if (isCut) "…" else ""
}
