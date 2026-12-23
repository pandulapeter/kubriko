/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.store

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import org.junit.Assume.assumeTrue
import java.io.File
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull

class ProjectBlockFilesTest {
    private val root = createTempDirectory().toFile()
    private val blocks = File(root, ".kubriko/blocks")
    private val wobble = EventDefinition(EventType.CUSTOM_BLOCK, name = "wobble", blocks = listOf(BlockDefinition.Log("wobble")))

    private fun store() = assertNotNull(
        File(root, ".kubriko/project.json").apply {
            parentFile.mkdirs()
            writeText("""{ "packageName": "com.example.game" }""")
        }.let { BlockTypeStore.open(root) },
    )

    @AfterTest
    fun tearDown() {
        root.deleteRecursively()
    }

    @Test
    fun aSavedProjectCustomBlockLoadsBackAndADeletedOneIsGone() {
        val store = store()
        store.saveDefinition(DefinitionKinds.PROJECT_BLOCKS, wobble)
        assertEquals(listOf(wobble), store.load().projectBlocks)
        store.deleteDefinition(DefinitionKinds.PROJECT_BLOCKS, "wobble")
        assertFalse(File(blocks, "wobble.json").exists())
        assertEquals(emptyList(), store.load().projectBlocks)
    }

    @Test
    fun aFileThatIsNoUsableCustomBlockIsReportedAndNotWrittenOver() {
        val store = store()
        blocks.mkdirs()
        File(blocks, "broken.json").writeText("{")
        File(blocks, "other.json").writeText("""{ "type": "customBlock", "name": "wobble" }""")
        File(blocks, "frame.json").writeText("""{ "type": "everyFrame" }""")
        File(blocks, "Shake.json").writeText("""{ "type": "customBlock", "name": "Shake" }""")
        val loaded = store.load()
        assertEquals(emptyList(), loaded.projectBlocks)
        assertEquals(
            listOf(".kubriko/blocks/Shake.json", ".kubriko/blocks/broken.json", ".kubriko/blocks/frame.json", ".kubriko/blocks/other.json"),
            loaded.unreadableFiles.map { it.path },
        )
        assertEquals(BlockTypeFileProblem.NameMismatch("wobble"), loaded.unreadableFiles.single { it.path.endsWith("other.json") }.problem)
        assertEquals(BlockTypeFileProblem.InvalidName("Shake"), loaded.unreadableFiles.single { it.path.endsWith("Shake.json") }.problem)
        val broken = EventDefinition(EventType.CUSTOM_BLOCK, name = "broken")
        assertEquals(".kubriko/blocks/broken.json", assertFailsWith<UnreadableDefinitionException> { store.saveDefinition(DefinitionKinds.PROJECT_BLOCKS, broken) }.file.path)
        File(blocks, "broken.json").writeText("""{ "type": "customBlock", "name": "broken" }""")
        store.saveDefinition(DefinitionKinds.PROJECT_BLOCKS, broken)
        assertEquals(listOf(broken), store.load().projectBlocks)
    }

    @Test
    fun aFileThatCannotBeReadIsNeitherDeletedNorMoved() {
        val store = store()
        blocks.mkdirs()
        File(blocks, "broken.json").writeText("{")
        store.load()
        store.deleteDefinition(DefinitionKinds.PROJECT_BLOCKS, "broken")
        store.renameDefinitionCase(DefinitionKinds.PROJECT_BLOCKS, "broken", "broKen")
        assertEquals(listOf("broken.json"), blocks.list().orEmpty().toList())
        assertEquals("{", File(blocks, "broken.json").readText())
    }

    @Test
    fun aCustomBlockNamedAsWindowsKeepsForADeviceIsReportedAsSuch() {
        val store = store()
        blocks.mkdirs()
        File(blocks, "aux.json").writeText("""{ "type": "customBlock", "name": "aux" }""")
        val loaded = store.load()
        assertEquals(emptyList(), loaded.projectBlocks)
        assertEquals(listOf(UnreadableBlockTypeFile(".kubriko/blocks/aux.json", BlockTypeFileProblem.NameReservedOnWindows("aux"))), loaded.unreadableFiles)
    }

    @Test
    fun twoFilesNamedAlikeIgnoringCaseAreBothLeftOut() {
        val store = store()
        blocks.mkdirs()
        File(blocks, "shake.json").writeText("""{ "type": "customBlock", "name": "shake" }""")
        File(blocks, "sHake.json").writeText("""{ "type": "customBlock", "name": "sHake" }""")
        assumeTrue(blocks.list().orEmpty().size == 2)
        val loaded = store.load()
        assertEquals(emptyList(), loaded.projectBlocks)
        assertEquals(BlockTypeFileProblem.DuplicateName(listOf(".kubriko/blocks/shake.json")), loaded.unreadableFiles.single { it.path.endsWith("sHake.json") }.problem)
    }

    @Test
    fun theCodeOfAnActorTypeCallingOneDeclaresIt() {
        val store = store()
        store.save(ActorTypeDefinition("Enemy", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.CallBlock("wobble"))))))
        store.saveDefinition(DefinitionKinds.PROJECT_BLOCKS, wobble)
        store.regenerateAll()
        assertContains(File(root, "src/commonMain/kotlin/com/example/game/generated/Enemy.kt").readText(), "fun wobble(")
    }
}
