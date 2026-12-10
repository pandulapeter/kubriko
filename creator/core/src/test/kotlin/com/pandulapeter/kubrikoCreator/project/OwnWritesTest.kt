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
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals

class OwnWritesTest {
    private val root = testDirectory()
    private val ownWrites = OwnWrites()

    private fun write(path: String) = File(root, path).apply {
        parentFile.mkdirs()
        writeText(path)
        ownWrites.record(this)
    }

    @Test
    fun writesAreAttributedToTheirWriters() {
        val early = write("early.json")
        val since = ownWrites.generation
        ownWrites.writer = "conversation"
        val agents = write("agents.json")
        ownWrites.writer = OwnWrites.USER
        val shared = write("shared.json")
        ownWrites.writer = "conversation"
        write("shared.json")
        ownWrites.writer = null
        val background = write("background.json")
        assertEquals(
            mapOf(agents to setOf("conversation"), shared to setOf(OwnWrites.USER, "conversation"), background to setOf(OwnWrites.CREATOR)).mapKeys { it.key.absoluteFile },
            ownWrites.writersSince(since),
        )
        assertEquals(setOf(early, agents, shared, background).map { it.absoluteFile }.toSet(), ownWrites.writtenSince(0))
    }

    @Test
    fun aWriteInsideWritingAsIgnoresTheCurrentWriter() {
        ownWrites.writer = "conversation"
        val queued = ownWrites.writingAs(setOf(OwnWrites.USER)) {
            thread { write("meanwhile.json") }.join()
            write("queued.json")
        }
        val unattributed = ownWrites.writingAs(emptySet()) { write("regenerated.kt") }
        assertEquals(
            mapOf(File(root, "meanwhile.json") to setOf("conversation"), queued to setOf(OwnWrites.USER), unattributed to setOf(OwnWrites.CREATOR)).mapKeys { it.key.absoluteFile },
            ownWrites.writersSince(0),
        )
    }
}
