/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.myBlocks

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlocksLibrary.Change
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlocksLibrary.Outcome
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import java.io.File
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class MyBlocksLibraryTest {
    private val folder = File(testDirectory(), "settings/blocks")
    private val library = MyBlocksLibrary(folder)
    private val spin = block("spin", "Hi")
    private val spinMore = block("spin", "Hello")

    private fun block(name: String, message: String) = MyBlock.of(EventDefinition(EventType.CUSTOM_BLOCK, name = name, parameters = listOf(PropertyDefinition.Number("turns", 2f)), blocks = listOf(BlockDefinition.Log(message))))

    private fun file(name: String, text: String) = File(folder, name).apply {
        parentFile.mkdirs()
        writeText(text)
    }

    @Test
    fun whatIsAddedIsReadByEveryOther() {
        assertEquals(MyBlocks(), library.refresh())
        assertIs<Outcome.Made>(library.apply(Change(put = listOf(spin))))
        assertEquals(listOf(spin), library.state.value.blocks)
        val read = MyBlocksLibrary(folder).refresh()
        assertEquals(listOf(spin), read.blocks)
        assertEquals(spin.version, read["spin"]?.version)
        assertTrue(File(folder, "spin.json").readText().endsWith("}\n"))
    }

    @Test
    fun aChangeIsTakenBackAndMadeAgain() {
        library.apply(Change(put = listOf(spin)))
        val undo = assertIs<Outcome.Made>(library.apply(Change(put = listOf(spinMore, block("turn", "Hey")), expected = mapOf("spin" to spin.version)))).inverse
        val redo = assertIs<Outcome.Made>(library.apply(undo)).inverse
        assertEquals(listOf(spin), library.state.value.blocks)
        assertIs<Outcome.Made>(library.apply(redo))
        assertEquals(listOf(spinMore, block("turn", "Hey")), library.state.value.blocks)
    }

    @Test
    fun whatAnotherWroteMeanwhileIsNeverReplaced() {
        library.refresh()
        MyBlocksLibrary(folder).apply(Change(put = listOf(spin)))
        assertEquals(Outcome.ChangedMeanwhile("spin"), library.apply(Change(put = listOf(spinMore))))
        assertEquals(Outcome.ChangedMeanwhile("spin"), library.apply(Change(remove = setOf("spin"), expected = mapOf("spin" to spinMore.version))))
        assertEquals(Outcome.ChangedMeanwhile("Spin"), library.apply(Change(put = listOf(block("Spin", "Hi")))), "They are one file on most disks.")
        assertEquals(listOf(spin), library.state.value.blocks, "And the one of the other shows from then on.")
    }

    @Test
    fun aFileThatCantBeReadStaysAsItIs() {
        val texts = mapOf(
            "broken" to "{ \"formatVersion\": 1, \"block\":",
            "unknown" to """{"formatVersion":1,"block":{"type":"customBlock","name":"unknown","fromTheFuture":true}}""",
            "written" to """{"formatVersion":1,"block":{"type":"customBlock","name":"written","kotlinBody":true}}""",
            "otherName" to """{"formatVersion":1,"block":{"type":"customBlock","name":"spin"}}""",
            "newer" to """{"formatVersion":99999,"block":"whatever"}""",
            "list" to "[]",
        )
        val files = texts.mapValues { (name, text) -> file("$name.json", text) }
        val unreadable = library.refresh().unreadable
        assertEquals(texts.keys, unreadable.map { it.name }.toSet())
        assertEquals(listOf("newer"), unreadable.filter { it.isNewer }.map { it.name })
        texts.keys.forEach { name ->
            assertEquals(name, assertIs<Outcome.Unreadable>(library.apply(Change(put = listOf(spin, block(name, "Hi"))))).file.name)
            assertIs<Outcome.Unreadable>(library.apply(Change(remove = setOf(name))))
        }
        assertEquals(texts, files.mapValues { it.value.readText() })
        assertFalse(File(folder, "spin.json").exists(), "It is all or nothing.")
        assertIs<Outcome.Made>(library.apply(Change(put = listOf(spin))), "The others go on working.")
    }

    @Test
    fun severalWritingAtOnceLoseNothing() {
        val threads = (0 until 8).map { index -> thread { repeat(5) { assertIs<Outcome.Made>(MyBlocksLibrary(folder, lockTimeoutInMilliseconds = 60_000).apply(Change(put = listOf(block("spin${index}x$it", "Hi"))))) } } }
        threads.forEach { it.join() }
        assertEquals(40, library.refresh().blocks.size)
    }

    @Test
    fun oneThatIsBeingWrittenForLongIsLeftAlone() {
        folder.mkdirs()
        FileChannel.open(File(folder, "library.lock").toPath(), StandardOpenOption.CREATE, StandardOpenOption.WRITE).use { channel ->
            channel.lock()
            assertEquals(Outcome.Busy, MyBlocksLibrary(folder, lockTimeoutInMilliseconds = 1).apply(Change(put = listOf(spin))))
        }
        assertIs<Outcome.Made>(library.apply(Change(put = listOf(spin))))
    }

    @Test
    fun aFileThatCantBeWrittenLeavesEverythingAsItWas() {
        library.apply(Change(put = listOf(spin)))
        file("turn.json/inside.txt", "A folder is where its file goes.")
        val outcome = library.apply(Change(put = listOf(spinMore, block("turn", "Hey")), expected = mapOf("spin" to spin.version)))
        assertEquals(File(folder, "turn.json").path, assertIs<Outcome.NotWritten>(outcome).path)
        assertEquals(listOf(spin), library.refresh().blocks)
    }

    @Test
    fun aFolderThatCantBeMadeIsSaid() {
        val taken = File(testDirectory(), "blocks").apply { writeText("A file.") }
        assertIs<Outcome.NotWritten>(MyBlocksLibrary(taken).apply(Change(put = listOf(spin))))
        assertEquals(MyBlocks(), MyBlocksLibrary(taken).refresh())
    }
}
