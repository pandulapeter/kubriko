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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import java.io.File
import java.io.IOException
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertTrue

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
        assertEquals(setOf(early, agents, shared, background).map { it.absoluteFile }.toSet(), ownWrites.writersSince(0).keys)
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

    @Test
    fun whatSomeoneElseWroteIsFoundBeforeItIsChanged() {
        val kept = write("kept.json")
        val edited = write("edited.json")
        val before = FileCheckpoints(root, File(root, ".kubriko/local/checkpoints"), ownWrites).take()
        edited.writeText("by someone else")
        val new = File(root, "new.json").apply { writeText("by someone else") }
        listOf(kept, edited, new, File(root, "missing.json")).forEach { file ->
            ownWrites.noteFound(file)
            write(file.name)
        }
        assertEquals(setOf("edited.json", "new.json"), ownWrites.foundSince(before, root))
        val after = FileCheckpoints(root, File(root, ".kubriko/local/checkpoints"), ownWrites).take()
        assertEquals(emptySet(), ownWrites.foundSince(after, root))
    }

    @Test
    fun whatACheckpointHoldsAlreadyIsNotFoundSince() {
        val file = write("edited.json").apply { writeText("by someone else") }
        val checkpoint = FileCheckpoints(root, File(root, ".kubriko/local/checkpoints"), ownWrites).take()
        ownWrites.noteFound(file)
        write("edited.json")
        assertEquals(emptySet(), ownWrites.foundSince(checkpoint, root))
    }

    @Test
    fun whatSomeoneElseWroteIntoADefinitionIsFoundBeforeItIsChanged() {
        File(root, ".kubriko").mkdirs()
        File(root, ".kubriko/project.json").writeText("""{ "packageName": "io.game" }""")
        val store = BlockTypeStore.open(root, ownWrites)!!
        listOf("Saved", "Deleted").forEach {
            store.save(ActorTypeDefinition(name = it), isReplacing = false)
            store.saveDefinition(DefinitionKinds.CUSTOM_EVENTS, CustomEventDefinition(name = it))
        }
        store.save(ActorTypeDefinition(name = "Cased"), isReplacing = false)
        val before = FileCheckpoints(root, File(root, ".kubriko/local/checkpoints"), ownWrites).take()
        val definitions = File(root, ".kubriko").walk().filter { it.isFile && it.nameWithoutExtension in setOf("Saved", "Deleted", "Cased") }.toList()
        assertEquals(5, definitions.size)
        definitions.forEach { it.appendText("\n") }
        store.save(ActorTypeDefinition(name = "Saved"), isReplacing = false)
        store.saveDefinition(DefinitionKinds.CUSTOM_EVENTS, CustomEventDefinition(name = "Saved"))
        store.delete("Deleted")
        store.deleteDefinition(DefinitionKinds.CUSTOM_EVENTS, "Deleted")
        store.renameCase(BlockTypeKind.ACTOR, "Cased", "CASED")
        assertEquals(definitions.map { it.relativeTo(root).invariantSeparatorsPath }.toSet(), ownWrites.foundSince(before, root))
    }

    @Test
    fun onlyWhatAnEditChangesIsAttributedAlsoWhenItFails() {
        val files = listOf("changed.txt", "same.txt").map { File(root, it).apply { writeText("before") } }
        ownWrites.writer = OwnWrites.USER
        assertFailsWith<IOException> {
            ownWrites.editing(files) {
                files.first().writeText("changed")
                throw IOException("The disk is full.")
            }
        }
        assertEquals(mapOf(files.first().absoluteFile to setOf(OwnWrites.USER)), ownWrites.writersSince(0))
        assertEquals(listOf(true, false), files.map(ownWrites::isAsLastWritten))
    }

    @Test
    fun whatAnAgentWroteIsRememberedThoughUndoingItsTurnMadeTheFileTheUsersAgain() {
        val before = ownWrites.generation
        val file = write("Ball.json")
        assertFalse(ownWrites.isWrittenByOthersSince(before), "Creator's own writes are nobody else's")
        ownWrites.record(file, setOf(OwnWrites.USER))
        assertFalse(ownWrites.isWrittenByOthersSince(before))
        ownWrites.record(file, setOf("conversation"))
        ownWrites.recordPutBack(file, isUsers = true)
        assertEquals(setOf(OwnWrites.USER), ownWrites.writersSince(before).values.single())
        assertTrue(ownWrites.isWrittenByOthersSince(before))
        assertFalse(ownWrites.isWrittenByOthersSince(ownWrites.generation))
    }
}
