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
import com.pandulapeter.kubrikoCreator.foundation.moveWithoutReplacing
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
        write("early.json")
        val since = ownWrites.generation
        ownWrites.writer = "conversation"
        write("agents.json")
        ownWrites.writer = OwnWrites.USER
        write("shared.json")
        ownWrites.writer = "conversation"
        write("shared.json")
        ownWrites.writer = null
        write("background.json")
        assertEquals(
            mapOf("agents.json" to setOf("conversation"), "shared.json" to setOf(OwnWrites.USER, "conversation"), "background.json" to setOf(OwnWrites.CREATOR)),
            ownWrites.writersSince(since, root),
        )
        assertEquals(setOf("early.json", "agents.json", "shared.json", "background.json"), ownWrites.writersSince(0, root).keys)
    }

    /**
     * A look that begins in between would otherwise never report the file.
     */
    @Test
    fun aRecordIsThereAsSoonAsTheGenerationItMade() {
        val file = File(root, "written.json")
        listOf<Pair<String, OwnWrites.() -> Unit>>(
            "record" to { record(file) },
            "recordForWatcher" to { recordForWatcher(file) },
            "recordPutBack" to { recordPutBack(file, isUsers = true) },
        ).forEach { (name, write) -> assertEquals(0, missedCountOf(RECORD_COUNT, write) { recordedSince(it).isNotEmpty() }, name) }
    }

    @Test
    fun whatAnEditChangedOrFoundIsThereAsSoonAsTheGenerationItMade() {
        val file = File(root, "edited.json").apply { writeText("by someone else") }
        fun OwnWrites.hasFoundSince(generation: Long) = foundSince(FileCheckpoint(hashes = emptyMap(), order = 0, ownWritesGeneration = generation), root).isNotEmpty()
        assertEquals(0, missedCountOf(EDIT_COUNT, { noteFound(file) }) { hasFoundSince(it) })
        assertEquals(0, missedCountOf(EDIT_COUNT, { editing(listOf(file)) { file.appendText(".") } }) { hasFoundSince(it) || writersSince(it, root).isNotEmpty() })
    }

    /**
     * How often nothing [isNoted] yet since the generation before one that [write] made, while another thread runs it [count] times.
     */
    private fun missedCountOf(count: Int, write: OwnWrites.() -> Unit, isNoted: OwnWrites.(Long) -> Boolean): Int {
        val ownWrites = OwnWrites()
        val writing = thread { repeat(count) { ownWrites.write() } }
        var missedCount = 0
        while (writing.isAlive) {
            val generation = ownWrites.generation
            if (generation > 0 && !ownWrites.isNoted(generation - 1)) missedCount++
        }
        return missedCount
    }

    @Test
    fun aWriteInsideWritingAsIgnoresTheCurrentWriter() {
        ownWrites.writer = "conversation"
        ownWrites.writingAs(setOf(OwnWrites.USER)) {
            thread { write("meanwhile.json") }.join()
            write("queued.json")
        }
        ownWrites.writingAs(emptySet()) { write("regenerated.kt") }
        assertEquals(
            mapOf("meanwhile.json" to setOf("conversation"), "queued.json" to setOf(OwnWrites.USER), "regenerated.kt" to setOf(OwnWrites.CREATOR)),
            ownWrites.writersSince(0, root),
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
    fun aFileRenamedOnlyInCapitalsIsAttributedUnderBothItsNames() {
        val old = write("coin.json")
        val before = FileCheckpoints(root, File(root, ".kubriko/local/checkpoints"), ownWrites).take()
        old.writeText("by someone else")
        ownWrites.noteFound(old)
        val renamed = File(root, "Coin.json")
        assertTrue(old.moveWithoutReplacing(renamed))
        ownWrites.writer = OwnWrites.USER
        ownWrites.record(old)
        ownWrites.record(renamed)
        ownWrites.noteFound(renamed.apply { writeText("by someone else again") })
        assertEquals(mapOf("coin.json" to setOf(OwnWrites.USER), "Coin.json" to setOf(OwnWrites.USER)), ownWrites.writersSince(before.ownWritesGeneration, root))
        assertEquals(setOf("coin.json", "Coin.json"), ownWrites.foundSince(before, root))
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
        assertEquals(mapOf("changed.txt" to setOf(OwnWrites.USER)), ownWrites.writersSince(0, root))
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
        assertEquals(setOf(OwnWrites.USER), ownWrites.writersSince(before, root).values.single())
        assertTrue(ownWrites.isWrittenByOthersSince(before))
        assertFalse(ownWrites.isWrittenByOthersSince(ownWrites.generation))
    }

    private companion object {
        const val RECORD_COUNT = 100_000
        const val EDIT_COUNT = 10_000
    }
}
