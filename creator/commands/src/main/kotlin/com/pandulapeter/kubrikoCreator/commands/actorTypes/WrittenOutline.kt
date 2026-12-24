/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.commands.actorTypes.WrittenSourceLine.Companion.ELSES
import com.pandulapeter.kubrikoCreator.commands.actorTypes.WrittenSourceLine.Companion.PLAIN_SECTION_STARTS
import com.pandulapeter.kubrikoCreator.commands.actorTypes.WrittenSourceLine.Companion.SECTION_STARTS

/**
 * Which of the lines of a text the ends written in it are for. Lines that can't be read may or may not have one, so of all the
 * ways to pair them, it is the one leaving out the least: an end for nothing, or a line without the end it most likely has.
 */
internal class WrittenOutline private constructor(private val hasEnd: BooleanArray, private val depths: IntArray) {

    /**
     * Whether the line at [index] opens a section with an end of its own.
     */
    fun hasEnd(index: Int): Boolean = hasEnd[index]

    /**
     * Whether the line at [index] is in such a section.
     */
    fun isInSection(index: Int): Boolean = depths[index] > 0

    companion object {
        private const val WITHOUT_ANYTHING_TO_END = 10
        private const val SECTION_WITHOUT_END = 10
        private const val END_FURTHER_IN = 13
        private const val IMPOSSIBLE = 1_000_000

        /**
         * @param mayBeHeading Whether a line that can't be read may be a heading, which has no end.
         * @param isSection Whether a line is the sentence of a Block opening a section.
         */
        fun of(lines: List<WrittenSourceLine>, mayBeHeading: (WrittenSourceLine) -> Boolean = { false }, isSection: (WrittenSourceLine) -> Boolean): WrittenOutline {
            val withoutEnd = IntArray(lines.size) { costWithoutEnd(lines[it], mayBeHeading, isSection) }
            val withEnd = IntArray(lines.size) { if (!lines[it].holdsLines || lines.hasEndAsFarInAs(it)) 0 else END_FURTHER_IN }
            val mostOpen = withoutEnd.count { it > 0 }
            // The least cost of the lines from each on, by how many sections are open there.
            val costs = Array(lines.size + 1) { IntArray(mostOpen + 2) { open -> if (it == lines.size && open == 0) 0 else IMPOSSIBLE } }
            // Of several lines as likely to have an end, it is the last one's.
            fun opens(index: Int, open: Int) = withoutEnd[index] > 0 && withEnd[index] + costs[index + 1][open + 1] < withoutEnd[index] + costs[index + 1][open]
            for (index in lines.indices.reversed()) {
                for (open in 0..mostOpen) {
                    val after = costs[index + 1]
                    costs[index][open] = when {
                        lines[index].isEnd -> if (open > 0) after[open - 1] else WITHOUT_ANYTHING_TO_END + after[0]
                        opens(index, open) -> withEnd[index] + after[open + 1]
                        else -> withoutEnd[index] + after[open]
                    }.coerceAtMost(IMPOSSIBLE)
                }
            }
            var open = 0
            val depths = IntArray(lines.size)
            val hasEnd = BooleanArray(lines.size) { index ->
                depths[index] = open
                val opensHere = !lines[index].isEnd && opens(index, open)
                if (opensHere) open++ else if (lines[index].isEnd && open > 0) open--
                opensHere
            }
            return WrittenOutline(hasEnd, depths)
        }

        /**
         * How unlikely it is that [line] has no end, or 0 if it can't have one.
         */
        private fun costWithoutEnd(line: WrittenSourceLine, mayBeHeading: (WrittenSourceLine) -> Boolean, isSection: (WrittenSourceLine) -> Boolean): Int = when {
            line.isEnd || line.isElse -> 0
            isSection(line) -> SECTION_WITHOUT_END
            mayBeHeading(line) -> 1
            // What an If goes on with, which has no end of its own.
            line.firstWord in ELSES -> 2
            line.firstWord in PLAIN_SECTION_STARTS -> 4
            line.firstWord in SECTION_STARTS -> if (line.holdsLines) 4 else 2
            line.holdsLines -> 3
            else -> 0
        }

        /**
         * Whether the lines the one at [index] holds are followed by an end as far in as it is.
         */
        private fun List<WrittenSourceLine>.hasEndAsFarInAs(index: Int): Boolean =
            subList(index + 1, size).firstOrNull { it.indent < this[index].indent || (it.indent == this[index].indent && !it.isElse && it.firstWord !in ELSES) }?.let { it.isEnd && it.indent == this[index].indent } == true
    }
}
