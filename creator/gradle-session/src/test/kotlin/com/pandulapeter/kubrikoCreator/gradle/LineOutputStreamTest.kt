/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.gradle

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LineOutputStreamTest {

    @Test
    fun linesAreSplitWithoutTheirLineBreaks() {
        val lines = mutableListOf<String>()
        LineOutputStream(lines::add).write("first\nsecond\r\n\nunfinished".toByteArray())
        assertEquals(listOf("first", "second", ""), lines)
    }

    @Test
    fun closingHandsOverTheLastUnfinishedLineOnce() {
        val lines = mutableListOf<String>()
        val stream = LineOutputStream(lines::add)
        stream.write("first\nunfinished\r".toByteArray())
        stream.close()
        stream.close()
        assertEquals(listOf("first", "unfinished"), lines)
    }

    @Test
    fun multiByteCharactersSurviveBeingWrittenOneByteAtATime() {
        val lines = mutableListOf<String>()
        val stream = LineOutputStream(lines::add)
        "Péter — ✓\n".toByteArray().forEach { stream.write(it.toInt()) }
        assertEquals(listOf("Péter — ✓"), lines)
    }

    @Test
    fun aLineOfMegabytesTornInItsCharactersIsHandedOverWhole() {
        val lines = mutableListOf<String>()
        val line = "é✓😀".repeat(300_000)
        val bytes = "$line\nnext\n".toByteArray()
        val stream = LineOutputStream(lines::add)
        (bytes.indices step CHUNK).forEach { stream.write(bytes, it, minOf(CHUNK, bytes.size - it)) }
        assertEquals(2, lines.size)
        assertTrue(line == lines.first(), "The line is whole.")
        assertEquals("next", lines.last())
    }

    @Test
    fun aCharacterNeverFinishedSpoilsOnlyItself() {
        val lines = mutableListOf<String>()
        val stream = LineOutputStream(lines::add)
        val torn = "Péter é".toByteArray().dropLast(1).toByteArray()
        stream.write(torn + "\nnext\n".toByteArray() + torn)
        stream.close()
        assertEquals(listOf("Péter \uFFFD", "next", "Péter \uFFFD"), lines)
    }

    private companion object {
        /**
         * Odd, so that it tears characters of two, three, and four bytes at every place.
         */
        const val CHUNK = 4_093
    }
}
