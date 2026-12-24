/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import com.pandulapeter.kubrikoCreator.actors.EventDefinition

/**
 * The rows of a type's page: for each of [events], its heading, then a row for each of its Blocks, or one saying there is none.
 */
internal class TypePageLayout(events: List<EventDefinition>) {
    val rows: List<Row> = events.flatMapIndexed { eventIndex, event ->
        listOf(Row.Heading(eventIndex)) + event.blocks.indices.map { Row.Block(eventIndex, it) }.ifEmpty { listOf(Row.Empty(eventIndex)) }
    }
    private val headings = IntArray(events.size).also { headings -> rows.forEachIndexed { index, row -> if (row is Row.Heading) headings[row.eventIndex] = index } }

    sealed interface Row {
        val eventIndex: Int

        data class Heading(override val eventIndex: Int) : Row

        data class Block(override val eventIndex: Int, val blockIndex: Int) : Row

        data class Empty(override val eventIndex: Int) : Row
    }

    /**
     * Before the Block at [blockIndex] of the Event at [eventIndex], or after its last one.
     */
    data class Place(val eventIndex: Int, val blockIndex: Int)

    fun headingOf(eventIndex: Int): Int = headings[eventIndex]

    fun headingOfOrNull(eventIndex: Int): Int? = headings.getOrNull(eventIndex)

    /**
     * The row of the Block at [blockIndex] of the Event at [eventIndex].
     */
    fun rowOf(eventIndex: Int, blockIndex: Int): Int = headings[eventIndex] + 1 + blockIndex

    /**
     * [rowOf], or null if there is no such Block.
     */
    fun rowOfOrNull(eventIndex: Int, blockIndex: Int): Int? = if (eventIndex in headings.indices) rowOf(eventIndex, blockIndex).takeIf { rows.getOrNull(it) == Row.Block(eventIndex, blockIndex) } else null

    /**
     * Where a Block dropped before the row at [gap], or after the last one, goes: into the Event of the row above.
     */
    fun placeOf(gap: Int): Place? = when (val above = rows.getOrNull((gap - 1).coerceAtLeast(0))) {
        is Row.Heading, is Row.Empty -> Place(above.eventIndex, 0)
        is Row.Block -> Place(above.eventIndex, above.blockIndex + 1)
        null -> null
    }
}
