/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.screenplay

import com.pandulapeter.kubrikoCreator.screenplay.PageChunks
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PageRegionTest {

    /**
     * What becomes of chunk [index] of the page of [old] chunks once it is one of [new] ones.
     */
    private fun regionOf(old: List<String>, index: Int, new: List<String>): PageRegion {
        val page = old.pageText()
        val chunk = PageChunks.of(page)[index]
        return regionAfterChange(PageChunks.frameOf(page, chunk), chunk.text, new.pageText())
    }

    private fun List<String>.pageText() = joinToString("\n\n", postfix = "\n")

    private fun PageRegion.with(text: String) = PageChunks.of(frame.compose(text)).map { it.text }

    @Test
    fun ofTwoChunksNextToEachOtherThatBothChangedOnlyTheOneMeantIsTheRegion() {
        val old = listOf("# H", "A", "B", "## M")
        val new = listOf("# H", "A2", "B2", "## M")
        assertEquals("A2", regionOf(old, 1, new).text)
        assertEquals("B2", regionOf(old, 2, new).text)
        assertEquals(listOf("# H", "A2", "mine", "## M"), regionOf(old, 2, new).with("mine"))
    }

    @Test
    fun aParagraphAddedBesideAChangedOneStaysOutOfTheRegion() {
        val old = listOf("# H", "The knight walks slowly.", "## M")
        val changed = "The knight walks very slowly."
        val added = "Bats sleep upside down."
        assertEquals(changed, regionOf(old, 1, listOf("# H", added, changed, "## M")).text)
        val before = regionOf(old, 1, listOf("# H", changed, added, "## M"))
        assertEquals(changed, before.text)
        assertEquals(listOf("# H", "mine", added, "## M"), before.with("mine"))
    }

    @Test
    fun aChunkGoneNextToAChangedOneIsNotTakenForIt() {
        val old = listOf("# H", "The knight walks slowly.", "Bats sleep upside down.", "## M")
        val new = listOf("# H", "The knight walks very slowly.", "## M")
        val gone = regionOf(old, 2, new)
        assertEquals("", gone.text)
        assertTrue(gone.isChanged)
        assertEquals(listOf("# H", "The knight walks very slowly.", "mine", "## M"), gone.with("mine"))
        assertEquals("The knight walks very slowly.", regionOf(old, 1, new).text)
    }

    @Test
    fun asManyChunksInOtherPlacesAreToldApartByTheirText() {
        val old = listOf("# H", "The knight walks slowly.", "Bats sleep upside down.", "## M")
        val new = listOf("# H", "Bats always sleep upside down.", "Rain falls on Mondays.", "## M")
        assertEquals("Bats always sleep upside down.", regionOf(old, 2, new).text)
    }

    @Test
    fun aPageOfThousandsOfLinesStillTellsItsChunksApart() {
        val old = (0..1_500).map { "Paragraph $it is here." }
        val new = old.mapIndexed { index, text ->
            when (index) {
                3, 1_400 -> "Another start of $index."
                700 -> "$text It has more."
                701 -> "$text It changed too."
                else -> text
            }
        }
        val region = regionOf(old, 700, new)
        assertEquals("Paragraph 700 is here. It has more.", region.text)
        assertEquals(new.toMutableList().also { it[700] = "mine" }, region.with("mine"))
        val unchanged = regionOf(old, 900, new)
        assertFalse(unchanged.isChanged)
        assertEquals(new.toMutableList().also { it[900] = "mine" }, unchanged.with("mine"))
    }

    @Test
    fun aLineLikeOthersIsFoundByTheOnesNextToItOnALongPage() {
        val old = (0..1_500).flatMap { listOf("Paragraph $it.", "Same.") }
        val new = old.toMutableList().also {
            it[0] = "Changed at the start."
            it[old.lastIndex] = "Changed at the end."
        }
        val region = regionOf(old, 1_001, new)
        assertFalse(region.isChanged)
        assertEquals(new.toMutableList().also { it[1_001] = "mine" }, region.with("mine"))
    }

    @Test
    fun keptLinesOfALongTextStayInOrder() {
        val old = (0..2_000).map { "Line $it" }
        val new = listOf("Line 1999") + old.subList(1, 1_999) + listOf("Line 0", "Line 2000 changed")
        val kept = keptLines(old, new)
        assertEquals(kept.filter { it >= 0 }.sorted(), kept.filter { it >= 0 })
        assertEquals(1_000, kept[1_000])
    }
}
