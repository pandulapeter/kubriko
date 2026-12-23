/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.session

import kotlinx.coroutines.runBlocking
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.OutputStream
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ProcessOutputTest {

    @Test
    fun aLineOfMegabytesReadInTornPiecesIsHandedOverWhole() = runBlocking {
        val line = "é✓😀".repeat(120_000)
        val lines = mutableListOf<String>()
        assertEquals(3, EndedProcess("first\n$line\nunfinished".toByteArray()).readLinesUntilExit(onLine = { lines += it }, stop = {}))
        assertEquals(listOf("first", "unfinished"), lines.filterIndexed { index, _ -> index != 1 })
        assertTrue(line == lines[1], "The line is whole.")
    }

    /**
     * A process that ended after printing [output], which arrives a few bytes at a time.
     */
    private class EndedProcess(output: ByteArray) : Process() {
        private val input = object : ByteArrayInputStream(output) {
            override fun read(target: ByteArray, offset: Int, length: Int) = super.read(target, offset, minOf(length, 7))
        }

        override fun getInputStream(): InputStream = input

        override fun getErrorStream(): InputStream = InputStream.nullInputStream()

        override fun getOutputStream(): OutputStream = OutputStream.nullOutputStream()

        override fun waitFor() = exitValue()

        override fun exitValue() = 3

        override fun pid() = 1L

        override fun destroy() = Unit
    }
}
