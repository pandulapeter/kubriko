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
}
