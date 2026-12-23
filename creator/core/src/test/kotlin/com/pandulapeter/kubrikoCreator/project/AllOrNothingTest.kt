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

import com.pandulapeter.kubrikoCreator.testing.testDirectory
import java.io.File
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith

class AllOrNothingTest {
    private val root = testDirectory()
    private val ownWrites = OwnWrites()

    @Test
    fun aChangeThatFailsLeavesEveryFileAsItWasAndCreatorsOwn() {
        val files = listOf("changed.txt", "deleted.txt", "made.txt", "untouched.txt").map { File(root, it) }
        val (changed, deleted, made, untouched) = files
        listOf(changed, deleted, untouched).forEach { it.writeText("old\r\n") }
        val failure = assertFailsWith<IOException> {
            ownWrites.allOrNothing(files) {
                changed.writeText("new")
                deleted.delete()
                made.writeText("new")
                throw IOException("The disk is full.")
            }
        }
        assertEquals("The disk is full.", failure.message)
        assertEquals(mapOf("changed.txt" to "old\r\n", "deleted.txt" to "old\r\n", "untouched.txt" to "old\r\n"), root.listFiles().orEmpty().associate { it.name to it.readText() })
        assertEquals(listOf(true, true, true, false), files.map(ownWrites::isAsLastWritten))
    }

    @Test
    fun aChangeThatSucceedsStays() {
        val file = File(root, "notes.txt").apply { writeText("old") }
        assertEquals("made", ownWrites.allOrNothing(listOf(file)) { "made".also { file.writeText("new") } })
        assertEquals("new", file.readText())
    }
}
