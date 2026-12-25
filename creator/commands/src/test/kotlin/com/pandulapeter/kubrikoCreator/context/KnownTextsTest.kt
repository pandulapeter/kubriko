/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class KnownTextsTest {
    private val root = createTempDirectory().toFile()
    private val reads = mutableListOf<String>()
    private var isLocked = false
    private val texts = KnownTexts(root) { path ->
        reads += path
        if (isLocked) null else File(root, path).readText()
    }

    private fun write(path: String, text: String) = File(root, path).apply { writeText(text) }.setLastModified(System.currentTimeMillis() - 60_000)

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun aFileIsReadAgainOnlyOnceItChangedAndForgottenOnceItIsNotAskedFor() {
        write("a", "1")
        repeat(2) { assertEquals(mapOf("a" to "1"), texts.read(listOf("a"))) }
        assertEquals(listOf("a"), reads)
        write("a", "12")
        assertEquals(mapOf("a" to "12"), texts.read(listOf("a")))
        assertEquals(emptyMap(), texts.read(emptyList()))
        texts.read(listOf("a"))
        assertEquals(3, reads.size)
    }

    @Test
    fun aFileThatCouldNotBeReadIsTriedAgain() {
        write("a", "1")
        isLocked = true
        assertEquals(emptyMap(), texts.read(listOf("a")))
        isLocked = false
        assertEquals(mapOf("a" to "1"), texts.read(listOf("a")))
    }
}
