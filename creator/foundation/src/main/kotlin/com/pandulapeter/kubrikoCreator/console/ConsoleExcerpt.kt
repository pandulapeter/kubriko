/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.console

import com.pandulapeter.kubrikoCreator.foundation.DomainText

/**
 * As much of what the console showed as the AI can read at once: once the entries added are longer than [maximumLength]
 * together, those in the middle go, so the first and the last ones stay, and errors go only when nothing else is left between
 * them. It never holds more than it gives.
 */
public class ConsoleExcerpt(private val maximumLength: Int = MAXIMUM_LENGTH) {
    private val kept = ArrayList<NumberedEntry>()
    private var length = 0
    private var addedCount = 0

    public fun add(entry: ConsoleEntry) {
        kept += NumberedEntry(addedCount++, entry)
        length += lengthOf(entry)
        while (length > maximumLength && kept.size > 2) length -= lengthOf(kept.removeAt(indexToLeaveOut()).entry)
    }

    /**
     * The entries kept, oldest first, with a [ConsoleEntry.Status] saying how many are missing wherever some are.
     */
    public fun entries(): List<ConsoleEntry> = buildList {
        var nextNumber = 0
        kept.forEach { (number, entry) ->
            if (number > nextNumber) add(ConsoleEntry.Status(EntriesLeftOut, arguments = listOf((number - nextNumber).toString())))
            add(entry)
            nextNumber = number + 1
        }
    }

    /**
     * The entry nearest to the middle that is no error, or the one in the middle when there are only errors, but never the
     * first or the last one.
     */
    private fun indexToLeaveOut(): Int {
        val middle = kept.size / 2
        for (distance in 0..middle) {
            if (isLeftOutFirst(middle - distance)) return middle - distance
            if (isLeftOutFirst(middle + distance)) return middle + distance
        }
        return middle
    }

    private fun isLeftOutFirst(index: Int) = index in 1..<kept.lastIndex && !isError(kept[index].entry)

    private fun isError(entry: ConsoleEntry) = entry is ConsoleEntry.Failing || (entry is ConsoleEntry.Status && entry.isError)

    private fun lengthOf(entry: ConsoleEntry): Int = ENTRY_LENGTH + when (entry) {
        is ConsoleEntry.Status -> entry.text.english.length + entry.arguments.sumOf { it.length }
        is ConsoleEntry.Failing -> entry.message.length
        is ConsoleEntry.BuildOutput -> entry.line.length
        is ConsoleEntry.Log -> entry.message.length
    }

    private data class NumberedEntry(
        val number: Int,
        val entry: ConsoleEntry,
    )

    /**
     * Only the AI reads it, so the user interface has no string for it.
     */
    private data object EntriesLeftOut : DomainText {
        override val english = "Left out here, since the console showed too much to read at once: %1\$s entries."
    }

    public companion object {
        /**
         * How long the texts of all the entries are at most.
         */
        public const val MAXIMUM_LENGTH: Int = 100_000

        /**
         * What an entry takes besides its text: its kind, where it is from, and the note of what is left out before it.
         */
        private const val ENTRY_LENGTH = 100
    }
}
