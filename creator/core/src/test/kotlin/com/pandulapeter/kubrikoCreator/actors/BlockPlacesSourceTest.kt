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

import com.pandulapeter.kubrikoCreator.testing.creatorSourceRoots
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class BlockPlacesSourceTest {

    /**
     * What gives something other Blocks in a copy or a new Event, though it is of nothing that has places to lose, and why: the
     * file, and what the Blocks are made by.
     */
    private val allowed = mapOf(
        "Place.kt: blocks" to "It hands the places on.",
        "BlockSections.kt: reaching" to "The Event is only asked about.",
        "BlockRun.kt: blocks" to "The Event is only asked about.",
        "BlockRun.kt: event.blocks.filterIndexed" to "The Event is only asked about.",
        "BlockExtraction.kt: blocks" to "The Event is new.",
        "AddEvent.kt: listOf" to "The Event is new.",
        "AddEvent.kt: blocks" to "The Event is new.",
        "CallMyBlock.kt: listOf" to "The Event is new.",
        "WaitingForEventCode.kt: listOfNotNull" to "The Event is new.",
        "TypeOutline.kt: blocks.mapNotNull" to "They are an outline.",
        "InsertWritten.kt: blocks.map" to "They were just read from a text.",
    )

    @Test
    fun anEventsBlocksAreReplacedOnlyWithTheirPlaces() {
        val found = creatorSourceRoots().flatMap { root ->
            File(root, "com/pandulapeter/kubrikoCreator").walkTopDown().filter { it.extension == "kt" }.flatMap { file -> file.readText().blocksGiven().map { "${file.name}: $it" } }
        }
        assertEquals(emptyList(), found - allowed.keys, "Use withBlocks or one of its kind (Place.kt): a copy with other Blocks doesn't know which of them is which.")
        assertEquals(allowed.keys.sorted(), found.sorted(), "Each allowed place is there once: drop the ones that are gone, and give a second one Blocks with their places.")
    }

    /**
     * What makes the `blocks` each copy or new Event in [this] source is given itself, unless there are none.
     */
    private fun String.blocksGiven(): List<String> = CALL.findAll(this).toList().flatMap { call ->
        val arguments = substring(call.range.last + 1, endOfCall(call.range.last + 1))
        BLOCKS.findAll(arguments)
            .filter { match -> arguments.substring(0, match.range.first).let { before -> before.count { it in OPENING } == before.count { it in CLOSING } } }
            .map { it.groupValues[1] }
    }

    private fun String.endOfCall(start: Int): Int {
        var depth = 1
        return (start until length).firstOrNull { index ->
            if (this[index] in OPENING) depth++
            if (this[index] in CLOSING) depth--
            depth == 0
        } ?: length
    }

    private companion object {
        val CALL = Regex("\\b(?:copy|EventDefinition)\\(")
        val BLOCKS = Regex("\\bblocks = (?!emptyList\\(\\))([\\w.]+)")
        const val OPENING = "([{"
        const val CLOSING = ")]}"
    }
}
