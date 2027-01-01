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
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.FolderedKind
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import com.pandulapeter.kubrikoCreator.testing.withoutOpening
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * A [BlockTypesController] writing to a real [BlockTypeStore], while something else changes the same files.
 */
@OptIn(ExperimentalCoroutinesApi::class, EditorMutation::class)
class BlockTypesOnDiskTest {
    private val root = testDirectory().also { File(it, ".kubriko/project.json").apply { parentFile.mkdirs() }.writeText("""{ "packageName": "com.example.game" }""") }
    private val store = checkNotNull(BlockTypeStore.open(root))
    private val ball = ActorTypeDefinition(name = "Ball")
    private val ballFile = File(root, ".kubriko/actors/Ball.json")
    private val wall = ActorTypeDefinition(name = "Wall")
    private val wallFile = File(root, ".kubriko/actors/Wall.json")
    private val dropped = mutableListOf<String>()
    private val overwritten = mutableListOf<OverwrittenDefinition>()
    private val unreadable = mutableListOf<UnreadableBlockTypeFile>()
    private var readableAgainCount = 0

    /**
     * Called once the files were read, before the controller has what they held.
     */
    private var onRead: () -> Unit = {}

    /**
     * Called once the folders of a kind were read, before the controller has them.
     */
    private var onFoldersRead: () -> Unit = {}

    private fun TestScope.controller() = BlockTypesController(
        repository = object : BlockTypeRepository by store {
            override fun read() = store.read().also { onRead() }

            override fun folders(kind: FolderedKind) = store.folders(kind).also { onFoldersRead() }
        },
        scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler)),
        ioDispatcher = UnconfinedTestDispatcher(testScheduler),
        listener = object : BlockTypesListener {
            override fun onSaved(haveTypesChanged: Boolean) = Unit

            override fun onSaveFailed(failure: FailedWrite) = Unit

            override fun onChangesDropped(file: UnreadableBlockTypeFile, keptPaths: List<String>) {
                dropped += keptPaths
            }

            override fun onOverwritten(definition: OverwrittenDefinition) {
                overwritten += definition
            }

            override fun onFileUnreadable(file: UnreadableBlockTypeFile) {
                unreadable += file
            }

            override fun onFilesReadableAgain() {
                readableAgainCount++
            }
        },
        writeDelayInMilliseconds = 100,
    ).also { advance(200) }

    private fun TestScope.advance(milliseconds: Long) {
        advanceTimeBy(milliseconds)
        runCurrent()
    }

    @Test
    fun aChangeMadeOutsideIsKeptThoughWhatWasReadOfItWasDropped() = runTest {
        store.save(ball)
        val controller = controller()
        val outside = """{ "name": "Ball", "width": 77 }"""
        ballFile.writeText(outside)
        onRead = {
            onRead = {}
            controller.put(ball.copy(width = 5f))
        }
        controller.reloadFromDisk()
        advance(200)
        assertEquals(listOf("Ball"), overwritten.map { it.name })
        assertEquals(outside, File(root, overwritten.single().keptPath).readText())
        assertEquals(listOf(ball.copy(width = 5f)), controller.types.value)
        assertEquals(listOf(ball.copy(width = 5f)), store.load().types)
    }

    @Test
    fun aFolderDeletedOutsideWhileTheFoldersAreReadStaysGoneOnceAReloadFoundItSo() = runTest {
        store.save(ball)
        val controller = controller()
        val folder = File(root, ".kubriko/actors/foes").apply { mkdirs() }
        var isReloaded = false
        onFoldersRead = {
            onFoldersRead = {}
            folder.delete()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { isReloaded = controller.reload() }
        }
        controller.refreshFolders(BlockTypeKind.ACTOR)
        assertTrue(isReloaded)
        assertEquals(emptySet(), controller.folders.value[BlockTypeKind.ACTOR])
    }

    @Test
    fun aFolderFoundWhileAReloadReadsThemStaysOnceItIsDone() = runTest {
        store.save(ball)
        val controller = controller()
        var isFound = false
        onFoldersRead = {
            onFoldersRead = {}
            File(root, ".kubriko/actors/foes").mkdirs()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
                controller.refreshFolders(BlockTypeKind.ACTOR)
                isFound = "foes" in controller.folders.value[BlockTypeKind.ACTOR].orEmpty()
            }
        }
        assertTrue(controller.reload())
        assertTrue(isFound)
        assertEquals(setOf("foes"), controller.folders.value[BlockTypeKind.ACTOR])
    }

    @Test
    fun aTypeWhoseFileCantBeOpenedStaysAsItWasWhileTheOtherChangesAreRead() = runTest {
        store.save(ball)
        store.save(wall)
        val controller = controller()
        ballFile.writeText("""{ "name": "Ball", "width": 77 }""")
        wallFile.writeText("""{ "name": "Wall", "width": 88 }""")
        withoutOpening(ballFile) {
            var isReloaded = false
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { isReloaded = controller.reload() }
            advance(2_200)
            assertTrue(isReloaded)
            assertEquals(listOf(ball, wall.copy(width = 88f)), controller.types.value)
            assertEquals(listOf(".kubriko/actors/Ball.json"), unreadable.map { it.path })
            assertIs<BlockTypeFileProblem.Unopened>(unreadable.single().problem)
            assertEquals(listOf("Ball", "Wall"), controller.takenNames)
            assertEquals(0, readableAgainCount)
        }
        advance(10_000)
        assertEquals(listOf(77f, 88f), controller.actorTypes.value.map { it.width })
        assertEquals(emptyList(), controller.unreadableFiles.value)
        assertEquals(1, readableAgainCount)
    }

    @Test
    fun onlyAChangeMadeOutsideIsKeptOfFilesThatCouldntBeOpenedWhenSavesTakeTheirPlace() = runTest {
        store.save(ball)
        store.save(wall)
        val controller = controller()
        val outside = """{ "name": "Ball", "width": 77 }"""
        ballFile.writeText(outside)
        withoutOpening(ballFile) {
            withoutOpening(wallFile) {
                controller.reloadFromDisk()
                advance(200)
            }
        }
        controller.putAll(listOf(ball.copy(width = 5f), wall.copy(width = 5f)))
        advance(200)
        assertEquals(listOf("Ball"), overwritten.map { it.name })
        assertEquals(outside, File(root, overwritten.single().keptPath).readText())
        assertEquals(listOf(ball.copy(width = 5f), wall.copy(width = 5f)), store.load().types)
    }

    @Test
    fun aTypeWhoseChangeWasDroppedIsAsItsFileWasLastThoughThatCantBeOpened() = runTest {
        val bouncer = wall.copy(events = listOf(EventDefinition(EventType.COLLISION, otherActorType = "Ball")))
        store.save(ball)
        store.save(bouncer)
        File(root, ".kubriko/actors/Brick.json").writeText("{")
        val controller = controller()
        withoutOpening(wallFile) {
            controller.rename("Ball", "Brick")
            advance(200)
            assertEquals(2, dropped.size)
            assertEquals(listOf(ball, bouncer), controller.types.value)
        }
    }

    @Test
    fun aCustomBlockOrCustomEventWhoseFileCantBeOpenedStaysAsItWas() {
        val wobble = EventDefinition(EventType.CUSTOM_BLOCK, name = "wobble")
        val hit = CustomEventDefinition("Hit")
        store.saveDefinition(DefinitionKinds.PROJECT_BLOCKS, wobble)
        store.saveDefinition(DefinitionKinds.CUSTOM_EVENTS, hit)
        store.load()
        withoutOpening(File(root, ".kubriko/blocks/wobble.json")) {
            withoutOpening(File(root, ".kubriko/events/Hit.json")) {
                val loaded = store.load()
                assertEquals(listOf(wobble), loaded.projectBlocks)
                assertEquals(listOf(hit), loaded.customEvents)
                assertEquals(listOf(".kubriko/blocks/wobble.json", ".kubriko/events/Hit.json"), loaded.unreadableFiles.map { it.path })
            }
        }
        assertEquals(emptyList(), store.load().unreadableFiles)
    }

    @Test
    fun aNewFileThatCantBeOpenedIsReportedAndReadOnceItCan() = runTest {
        val controller = controller()
        ballFile.apply { parentFile.mkdirs() }.writeText("""{ "name": "Ball" }""")
        withoutOpening(ballFile) {
            controller.reloadFromDisk()
            advance(200)
            assertIs<BlockTypeFileProblem.Unopened>(controller.unreadableFiles.value.single().problem)
        }
        advance(2_000)
        assertEquals(listOf(ball), controller.types.value)
        assertEquals(emptyList(), controller.unreadableFiles.value)
    }

    @Test
    fun aSaveOverAFixedFileThatCantBeOpenedYetWaitsRatherThanBeingDropped() = runTest {
        ballFile.apply { parentFile.mkdirs() }.writeText("{")
        val controller = controller()
        ballFile.writeText("""{ "name": "Ball" }""")
        withoutOpening(ballFile) {
            controller.put(ball.copy(width = 5f))
            advance(200)
            assertEquals(emptyList(), dropped)
            assertEquals(listOf(ball.copy(width = 5f)), controller.types.value)
        }
        advance(2_200)
        assertEquals(listOf(ball.copy(width = 5f)), store.load().types)
        assertEquals(listOf(ball.copy(width = 5f)), controller.types.value)
    }

    @Test
    fun aRenameToTheNameOfABrokenFileIsDroppedWithWhatItWouldHaveSavedKept() = runTest {
        store.save(ball)
        val brickFile = File(root, ".kubriko/actors/Brick.json").apply { writeText("{") }
        val controller = controller()
        controller.rename("Ball", "Brick")
        advance(200)
        assertEquals("{", brickFile.readText())
        assertEquals(DefinitionJson.encode(ball), ballFile.readText())
        assertEquals(listOf(".kubriko/local/overwritten/1-Brick.json"), dropped)
        assertEquals(DefinitionJson.encode(ball.withName("Brick")), File(root, dropped.single()).readText())
        assertEquals(listOf(ball), controller.types.value)
    }
}
