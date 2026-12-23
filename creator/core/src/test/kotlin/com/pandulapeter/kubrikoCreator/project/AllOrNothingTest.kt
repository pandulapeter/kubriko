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

import com.pandulapeter.kubrikoCreator.foundation.writeTextAtomically
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertContains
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
                changed.writeTextAtomically("new")
                deleted.delete()
                made.writeTextAtomically("new")
                throw IOException("The disk is full.")
            }
        }
        assertEquals("The disk is full.", failure.message)
        assertEquals(mapOf("changed.txt" to "old\r\n", "deleted.txt" to "old\r\n", "untouched.txt" to "old\r\n"), root.listFiles().orEmpty().associate { it.name to it.readText() })
        assertEquals(listOf(true, true, true, false), files.map(ownWrites::isAsLastWritten))
    }

    /**
     * An editor may save a file in the moment between the change's write and the one that fails.
     */
    @Test
    fun whatSomeoneElseWritesMeanwhileStaysAndIsntCreatorsOwn() {
        val files = listOf("changed.txt", "shared.txt", "saved.txt", "created.txt").map { File(root, it) }
        val (changed, shared, saved, created) = files
        listOf(changed, shared, saved).forEach { it.writeText("old") }
        val failure = assertFailsWith<IOException> {
            ownWrites.allOrNothing(files) {
                listOf(changed, shared).forEach { it.writeTextAtomically("new") }
                listOf(shared, saved, created).forEach { it.writeText("the user's") }
                throw IOException("The disk is full.")
            }
        }
        assertEquals(listOf("old", "the user's", "the user's", "the user's"), files.map { it.readText() })
        assertEquals(listOf(true, false, false, false), files.map(ownWrites::isAsLastWritten))
        assertContains(failure.suppressedExceptions.single().message.orEmpty(), shared.name)
    }

    @Test
    fun aFileMovedAsideIsMovedBack() {
        val (file, aside) = listOf("palette.json", "palette.json.bak").map { File(root, it) }
        file.writeText("broken")
        assertFailsWith<IOException> {
            ownWrites.allOrNothing(listOf(file, aside)) {
                Files.move(file.toPath(), aside.toPath())
                throw IOException("The disk is full.")
            }
        }
        assertEquals(mapOf("palette.json" to "broken"), root.listFiles().orEmpty().associate { it.name to it.readText() })
    }

    @Test
    fun aChangeThatSucceedsStays() {
        val file = File(root, "notes.txt").apply { writeText("old") }
        assertEquals("made", ownWrites.allOrNothing(listOf(file)) { "made".also { file.writeText("new") } })
        assertEquals("new", file.readText())
    }
}
