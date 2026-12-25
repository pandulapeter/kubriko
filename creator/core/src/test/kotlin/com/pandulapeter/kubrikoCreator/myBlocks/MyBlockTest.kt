/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.myBlocks

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.MyBlockOrigin
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class MyBlockTest {
    private fun block(name: String, vararg blocks: BlockDefinition) = EventDefinition(EventType.CUSTOM_BLOCK, name = name, blocks = blocks.toList())

    @Test
    fun itsVersionTellsItsContentAndNothingElse() {
        val version = MyBlock.of(block("spin", BlockDefinition.Log("Hi"))).version
        assertEquals("eeb3a74705766c11", version, "A version changed by itself makes every copy in every project look changed.")
        assertEquals(version, MyBlock.of(block("spin", BlockDefinition.Log("Hi")).copy(origin = MyBlockOrigin("spin", "older"))).version)
        assertNotEquals(version, MyBlock.of(block("spin", BlockDefinition.Log("Hello"))).version)
    }

    @Test
    fun itHasTheNamesOfTheLibraryWhateverTheProjectCallsThem() {
        val here = block("spin2", BlockDefinition.CallBlock("turn3"), BlockDefinition.Kotlin("turn3()"))
        val there = MyBlock.of(block("spin", BlockDefinition.CallBlock("turn"), BlockDefinition.Kotlin("turn()")))
        assertEquals(there, MyBlock.of(here, mapOf("spin2" to "spin", "turn3" to "turn")))
        assertEquals(setOf("turn"), there.calledNames)
    }

    @Test
    fun oneTakesThePlaceOfAnotherOfItsNameForThoseCallingIt() {
        val turn = MyBlock.of(block("turn"))
        val library = MyBlocks(listOf(MyBlock.of(block("spin", BlockDefinition.CallBlock("turn"))), turn))
        val waiting = MyBlock.of(block("turn", TimeBlock.Wait()))
        assertEquals(emptySet(), library.takingTime)
        val changed = library.with(listOf(waiting, MyBlock.of(block("hop"))))
        assertEquals(listOf("hop", "spin", "turn"), changed.blocks.map { it.name })
        assertEquals(setOf("spin", "turn"), changed.takingTime)
        assertEquals(listOf("hop", "spin", "turn"), changed.scope.customBlocks.map { it.name }.sorted())
    }

    @Test
    fun twoNamesAreExchanged() {
        val renamed = block("a", BlockDefinition.CallBlock("b"), BlockDefinition.CallBlock("c")).withProjectBlocksRenamed(mapOf("a" to "b", "b" to "a"))
        assertEquals(block("b", BlockDefinition.CallBlock("a"), BlockDefinition.CallBlock("c")), renamed)
    }

    @Test
    fun itIsCalledLikeOneThatTakesAndGivesTheSame() {
        val block = MyBlock.of(block("spin").copy(parameters = listOf(PropertyDefinition.Number("turns"))))
        assertTrue(block.isCalledLike(block("other").copy(parameters = listOf(PropertyDefinition.Number("turns")))))
        assertFalse(block.isCalledLike(block("spin")))
        assertFalse(block.isCalledLike(block("spin").copy(parameters = listOf(PropertyDefinition.Text("turns")))))
    }

    @Test
    fun oneNeedsWhatItCallsAndWhatThatCalls() {
        val turn = MyBlock.of(block("turn"))
        val spin = MyBlock.of(block("spin", BlockDefinition.CallBlock("turn")))
        val dance = MyBlock.of(block("dance", BlockDefinition.CallBlock("spin"), BlockDefinition.CallBlock("turn")))
        assertEquals(listOf(turn, spin, dance), MyBlocks(listOf(dance, spin, turn)).closureOf("dance"))
        assertNull(MyBlocks(listOf(dance, spin)).closureOf("dance"))
        assertEquals(listOf(dance, spin), MyBlocks(listOf(dance, spin, turn)).callersOf("turn"))
    }
}
