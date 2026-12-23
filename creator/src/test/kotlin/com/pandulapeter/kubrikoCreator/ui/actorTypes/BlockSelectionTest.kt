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

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.ui.components.ListItemKeys
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BlockSelectionTest {
    private val a = BlockDefinition.Log("a")
    private val b = BlockDefinition.Log("b")
    private val c = BlockDefinition.Log("c")

    /**
     * a, an if holding b and, otherwise, c, and a Stop.
     */
    private val sectioned = listOf(a, BlockDefinition.If(), b, BlockDefinition.Else, c, BlockDefinition.End, BlockDefinition.Stop())
    private val itemKeys = ListItemKeys<BlockDefinition>()
    private val selection = BlockSelection()

    private fun show(vararg blocks: BlockDefinition) = show(blocks.toList())

    private fun show(blocks: List<BlockDefinition>) = selection.follow(blocks, itemKeys.update(blocks), BlockNesting.of(blocks).first)

    private fun keyOf(index: Int) = itemKeys.update(selection.blocks)[index]

    private fun closed(blocks: List<BlockDefinition>, from: Int, to: Int = from) = BlockNesting.of(blocks).first.closedRange(from, to)

    @Test
    fun aRunIsClosedOverTheSectionsItReachesInto() {
        assertEquals(0..0, closed(sectioned, 0))
        assertEquals(1..5, closed(sectioned, 1), "a section is taken from the Block that opens it")
        assertEquals(2..2, closed(sectioned, 2), "a Block in a section goes alone")
        assertEquals(0..5, closed(sectioned, 0, 2), "from outside")
        assertEquals(1..6, closed(sectioned, 6, 4), "from inside outwards, upwards")
        assertEquals(1..5, closed(sectioned, 2, 4), "across an else")
        assertEquals(1..5, closed(sectioned, 4, 5), "onto an end")
    }

    @Test
    fun aSectionInAnotherIsTakenWithoutIt() {
        val nested = listOf(BlockDefinition.Repeat(), a, BlockDefinition.If(), b, BlockDefinition.End, c, BlockDefinition.End)
        assertEquals(2..4, closed(nested, 2))
        assertEquals(1..4, closed(nested, 1, 3))
        assertEquals(2..5, closed(nested, 5, 3))
        assertEquals(0..6, closed(nested, 4, 6))
    }

    @Test
    fun aMarkAloneAndASectionWithoutAnEndAreWhatTheyAre() {
        assertEquals(3..3, closed(sectioned, 3))
        assertEquals(5..5, closed(sectioned, 5))
        assertEquals(1..2, closed(listOf(a, BlockDefinition.If(), b), 1))
        assertEquals(0..0, closed(listOf(BlockDefinition.End, a), 0))
    }

    @Test
    fun theFirstKeySelectsWhereTheKeysAreAndTheNextGoOn() {
        show(a, b, c)
        assertNull(selection.range)
        selection.move(by = 1, isExtending = false)
        assertEquals(0..0, selection.range)
        selection.move(by = 1, isExtending = false)
        assertEquals(1..1, selection.range)
        selection.move(by = 1, isExtending = true)
        assertEquals(1..2, selection.range)
        selection.move(by = 1, isExtending = true)
        assertEquals(1..2, selection.range, "there is nothing below")
        selection.move(by = -1, isExtending = true)
        selection.move(by = -1, isExtending = true)
        assertEquals(0..1, selection.range, "past where it began, it grows the other way")
        selection.jump(isToEnd = true, isExtending = false)
        assertEquals(2..2, selection.range)
        selection.jump(isToEnd = false, isExtending = true)
        assertEquals(0..2, selection.range)
    }

    @Test
    fun extendingPassesAWholeSectionWithOneKey() {
        show(sectioned)
        selection.select(keyOf(0))
        selection.move(by = 1, isExtending = true)
        assertEquals(0..5, selection.range)
        selection.move(by = 1, isExtending = true)
        assertEquals(0..6, selection.range)
        selection.move(by = -1, isExtending = true)
        assertEquals(0..5, selection.range)
        selection.move(by = -1, isExtending = true)
        assertEquals(0..0, selection.range)
    }

    @Test
    fun theSelectionFollowsItsBlocksThroughChangesAroundIt() {
        show(a, b, c)
        selection.select(keyOf(1))
        show(BlockDefinition.Stop(), a, b, c)
        assertEquals(2..2, selection.range)
        show(BlockDefinition.Stop(), a, BlockDefinition.Log("b, edited"), c)
        assertEquals(2..2, selection.range)
    }

    @Test
    fun aSelectedBlockRemovedByAnotherLeavesNothingSelectedAndTheKeysWhereItWas() {
        show(a, b, c)
        selection.select(keyOf(1))
        assertFalse(show(a, c))
        assertNull(selection.range)
        selection.move(by = 1, isExtending = false)
        assertEquals(1..1, selection.range)
    }

    @Test
    fun aRunLosingAnEndKeepsTheRest() {
        show(a, b, c)
        selection.select(keyOf(1))
        selection.extendTo(keyOf(2))
        show(a, b)
        assertEquals(1..1, selection.range)
    }

    @Test
    fun whatACommandLeavesIsSelectedOnceTheListShowsIt() {
        show(a, b)
        selection.select(keyOf(0))
        selection.selectAfter(listOf(a, b, a, b), selected = 2..3)
        assertEquals(0..0, selection.range)
        assertTrue(show(a, b, a, b))
        assertEquals(2..3, selection.range)
    }

    @Test
    fun aChangeMadeByAnotherFirstSelectsNothingElse() {
        show(a, b)
        selection.select(keyOf(0))
        selection.selectAfter(listOf(a, a, b), selected = 1..1)
        assertFalse(show(c, a, b))
        assertFalse(show(a, a, b))
        assertEquals(1, selection.range?.count())
        assertEquals(a, selection.blocks[checkNotNull(selection.range).first])
    }

    @Test
    fun whatIsAddedToAnEmptyEventIsSelectedToo() {
        show()
        assertNull(selection.move(by = 1, isExtending = false))
        selection.selectAfter(listOf(a), selected = 0..0)
        assertFalse(show())
        assertTrue(show(a))
        assertEquals(0..0, selection.range)
    }

    @Test
    fun allIsSelectedFromAnywhere() {
        show(sectioned)
        selection.select(keyOf(2))
        selection.selectAll()
        assertEquals(0..6, selection.range)
        selection.clear()
        assertNull(selection.range)
    }
}
