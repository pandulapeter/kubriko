/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import com.pandulapeter.kubrikoCreator.testing.testDirectory
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class WebGameCopiesTest {
    private val root = testDirectory()
    private val distribution = File(root, "dist")
    private val copies = WebGameCopies(distribution, File(root, "copies"))

    private fun write(path: String, text: String, time: Long) = File(distribution, path).apply {
        parentFile.mkdirs()
        writeText(text)
        assertTrue(setLastModified(time))
    }

    private fun File.contents() = walk().filter { it.isFile }.associate { it.toRelativeString(this).replace(File.separatorChar, '/') to it.readText() }

    @Test
    fun aCopyIsMadeAsTheDistributionIsNowWithoutCopyingWhatStayedTheSame() {
        val time = 1_700_000_000_000
        val engine = write("engine.wasm", "same", time)
        write("game.wasm", "old!", time)
        write("files/gone.json", "{}", time)
        write("page", "a file", time)
        val first = copies.copy()
        copies.onServed(first)
        val second = copies.copy()
        copies.onServed(second)
        assertNotEquals(first, second)
        assertEquals(distribution.contents(), second.contents())
        // Tells whether it is copied again.
        File(first, "engine.wasm").apply { writeText("SAME") }.setLastModified(engine.lastModified())
        write("game.wasm", "new!", time + 10_000)
        File(distribution, "files").deleteRecursively()
        File(distribution, "page").delete()
        write("page/index.html", "a folder", time)
        assertEquals(first, copies.copy())
        assertEquals(mapOf("engine.wasm" to "SAME", "game.wasm" to "new!", "page/index.html" to "a folder"), first.contents())
        assertFalse(File(first, "files").exists())
        assertEquals("old!", File(second, "game.wasm").readText(), "what is served stays")
    }
}
