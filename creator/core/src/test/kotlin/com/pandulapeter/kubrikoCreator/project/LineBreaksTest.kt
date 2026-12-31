/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.project

import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

class LineBreaksTest {

    @Test
    fun aNewLineTakesTheLineBreakOfTheOneBeforeIt() {
        assertEquals("a\r\nnew\r\nb\nc", "a\nnew\nb\nc".withEachLineBreakOf("a\r\nb\nc"))
        assertEquals("a\r\nb\nc\nnew", "a\nb\nc\nnew".withEachLineBreakOf("a\r\nb\nc"))
        assertEquals("new\r\na\r\nb", "new\na\nb".withEachLineBreakOf("a\r\nb"))
    }

    @Test
    fun linesChangedInSeveralPlacesKeepTheirLineBreaks() {
        assertEquals("x\r\nb\ny\r\nd\n", "x\nb\ny\nd\n".withEachLineBreakOf("a\r\nb\nc\r\nd\n"))
    }

    @Test
    fun whateverIsEditedInOnePlaceLeavesEveryOtherLineBreakAsItWas() = repeat(2_000) { seed ->
        val random = Random(seed)
        fun lines(count: Int) = List(count) { "${if (random.nextInt(4) == 0) "" else random.nextInt(5)}" + if (random.nextBoolean()) "\r\n" else "\n" }
        val before = lines(random.nextInt(4))
        val after = lines(random.nextInt(4))
        val original = (before + lines(random.nextInt(4)) + after).joinToString("")
        // Words no line of the original has, so that which lines were kept is plain.
        val typed = List(random.nextInt(4)) { "new$it\n" }
        val edited = (before + typed + after).joinToString("").withUnixLineBreaks()
        val written = edited.withEachLineBreakOf(original)
        assertEquals(edited, written.withUnixLineBreaks(), "Seed $seed")
        if ("\r\n" in original) {
            assertEquals(before.joinToString(""), written.take(before.sumOf { it.length }), "Seed $seed")
            if (typed.isNotEmpty()) assertEquals(after.joinToString(""), written.takeLast(after.sumOf { it.length }), "Seed $seed")
        }
        assertEquals(original, original.withUnixLineBreaks().withEachLineBreakOf(original).takeIf { "\r\n" in original } ?: original, "Seed $seed")
    }

    @Test
    fun theLinesBetweenTwoEditsKeepTheirLineBreaksWhenTheirNumberChanges() {
        assertEquals("x\r\nb\nc\nnew\nd\n", "x\nb\nc\nnew\nd\n".withEachLineBreakOf("a\r\nb\nc\nd\n"))
        assertEquals("x\nb\r\nc\r\nnew\r\nd\r\n", "x\nb\nc\nnew\nd\n".withEachLineBreakOf("a\nb\r\nc\r\nd\r\n"))
        val long = (0..3_000).map { "Line $it" + if (it % 3 == 0) "\r\n" else "\n" }
        val edited = listOf("New.\r\n") + long.subList(0, 5) + long.subList(7, 2_990) + "More.\n" + long.subList(2_990, 3_001)
        assertEquals(edited.joinToString(""), edited.joinToString("").withUnixLineBreaks().withEachLineBreakOf(long.joinToString("")))
    }

    @Test
    fun whateverIsEditedInSeveralPlacesLeavesEveryOtherLineBreakAsItWas() = repeat(2_000) { seed ->
        val random = Random(seed)
        val original = List(random.nextInt(1, 12)) { "line$it${if (random.nextInt(8) == 0) "\r" else ""}." + if (random.nextBoolean()) "\r\n" else "\n" }
        val edited = original.flatMapIndexed { index, line ->
            when (random.nextInt(8)) {
                0 -> emptyList()
                1 -> listOf("changed$index\n")
                2 -> listOf(line, "new$index\n")
                3 -> List(random.nextInt(1, 4)) { "new$index.$it\n" }
                else -> listOf(line)
            }
        }
        val written = edited.joinToString("").withUnixLineBreaks().withEachLineBreakOf(original.joinToString(""))
        assertEquals(edited.joinToString("").withUnixLineBreaks(), written.withUnixLineBreaks(), "Seed $seed")
        val writtenLines = written.split('\n').map { "$it\n" }.toSet()
        if (original.any { it.endsWith("\r\n") }) assertEquals(emptyList(), edited.filter { it in original && it !in writtenLines }, "Seed $seed")
    }
}
