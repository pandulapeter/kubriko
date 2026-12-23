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
     * Where the Blocks of something are replaced in a copy of it, though what is copied keeps no places to lose, and why.
     */
    private val allowed = mapOf(
        "Place.kt" to "It hands the places on.",
        "BlockSections.kt" to "The Event is only asked about.",
        "AddEvent.kt" to "The Event is new.",
        "BlockPalette.kt" to "They are search results.",
        "TypeOutline.kt" to "They are an outline.",
    )

    @Test
    fun anEventsBlocksAreReplacedOnlyWithTheirPlaces() {
        val files = creatorSourceRoots().flatMap { root ->
            File(root, "com/pandulapeter/kubrikoCreator").walkTopDown().filter { it.extension == "kt" && it.readText().copiesBlocks() }.map { it.name }
        }
        assertEquals(allowed.keys.sorted(), files.sorted(), "Use withBlocks or one of its kind (Place.kt): a copy with other Blocks doesn't know which of them is which.")
    }

    /**
     * Whether a call of `copy` in [this] source gives `blocks` itself anything but an empty list.
     */
    private fun String.copiesBlocks() = COPY.findAll(this).any { call ->
        val arguments = substring(call.range.last + 1, endOfCall(call.range.last + 1))
        BLOCKS.findAll(arguments).any { match -> arguments.substring(0, match.range.first).let { before -> before.count { it in OPENING } == before.count { it in CLOSING } } }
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
        val COPY = Regex("\\bcopy\\(")
        val BLOCKS = Regex("\\bblocks = (?!emptyList\\(\\))")
        const val OPENING = "([{"
        const val CLOSING = ")]}"
    }
}
