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

import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class FileCheckpointsTest {
    private val root = createTempDirectory().toFile()
    private val checkpoints = FileCheckpoints(root, File(root, ".kubriko/local/checkpoints"))

    private fun file(path: String) = File(root, path)

    private fun write(path: String, text: String) = file(path).apply { parentFile.mkdirs() }.writeText(text)

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun whatChangedIsPutBackByteForByte() {
        write("src/Game.kt", "a\r\nb")
        write("deleted.txt", "gone")
        file("image.png").writeBytes(byteArrayOf(0, -1, 13, 10))
        val before = checkpoints.take()
        write("src/Game.kt", "changed")
        file("deleted.txt").delete()
        file("image.png").writeBytes(byteArrayOf(1))
        write("new/file.txt", "new")
        val after = checkpoints.take()
        assertEquals(listOf("deleted.txt", "image.png", "new/file.txt", "src/Game.kt"), before.changesUntil(after))
        assertEquals(emptyList(), checkpoints.restore(before, after))
        assertEquals("a\r\nb", file("src/Game.kt").readText())
        assertEquals("gone", file("deleted.txt").readText())
        assertContentEquals(byteArrayOf(0, -1, 13, 10), file("image.png").readBytes())
        assertFalse(file("new/file.txt").exists())
        assertEquals(emptyList(), before.changesUntil(checkpoints.take()))
    }

    @Test
    fun whatChangedSinceOrIsExcludedIsLeftAlone() {
        listOf("turn", "later", "users").forEach { write("$it.txt", "before") }
        val before = checkpoints.take()
        listOf("turn", "later", "users").forEach { write("$it.txt", "changed") }
        val after = checkpoints.take()
        write("later.txt", "changed again")
        assertEquals(listOf("later.txt", "users.txt"), checkpoints.restore(before, after, excluded = setOf("users.txt")))
        assertEquals(listOf("before", "changed again", "changed"), listOf("turn", "later", "users").map { file("$it.txt").readText() })
    }

    @Test
    fun buildFoldersAreNotKept() {
        write("build/out.txt", "a")
        val before = checkpoints.take()
        write("build/out.txt", "b")
        assertEquals(emptyList(), before.changesUntil(checkpoints.take()))
    }
}
