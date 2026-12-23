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
import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class OverwrittenDefinitionsTest {
    private val root = testDirectory().also { File(it, ".kubriko/project.json").apply { parentFile.mkdirs() }.writeText("""{ "packageName": "com.example.game" }""") }
    private val store = checkNotNull(BlockTypeStore.open(root))
    private val ball = ActorTypeDefinition(name = "Ball")
    private val ballFile = File(root, ".kubriko/actors/Ball.json")
    private val outside = """{ "name": "Ball", "width": 77 }"""

    @Test
    fun aChangeMadeOutsideSinceTheTypeWasReadIsKeptWhenASaveTakesItsPlace() {
        store.save(ball)
        store.load()
        store.save(ball.copy(width = 2f))
        assertEquals(emptyList(), store.takeOverwritten())
        ballFile.writeText(outside)
        store.save(ball.copy(width = 3f))
        assertEquals(listOf(OverwrittenDefinition("Ball", ".kubriko/local/overwritten/1-Ball.json")), store.takeOverwritten())
        assertEquals(outside, File(root, ".kubriko/local/overwritten/1-Ball.json").readText())
        assertEquals(listOf(ball.copy(width = 3f)), store.load().types)
        store.save(ball.copy(width = 4f))
        assertEquals(emptyList(), store.takeOverwritten())
    }

    @Test
    fun aChangeMadeOutsideIsKeptWhenTheTypeIsDeletedMovedOrRenamedInCase() {
        store.save(ball)
        store.load()
        ballFile.writeText(outside)
        store.save(ball.withFolder("toys"))
        val moved = File(root, ".kubriko/actors/toys/Ball.json")
        moved.writeText(outside)
        store.renameCase(BlockTypeKind.ACTOR, "Ball", "BALL")
        store.save(ball.withFolder("toys").withName("BALL"))
        File(root, ".kubriko/actors/toys/BALL.json").writeText(outside)
        store.delete("BALL")
        assertEquals(listOf("1-Ball.json", "2-BALL.json", "3-BALL.json"), store.takeOverwritten().map { it.keptPath.substringAfterLast('/') })
        assertEquals(emptyList(), store.load().types)
    }

    @Test
    fun aFileMadeOutsideUnderTheNameOfANewTypeIsKept() {
        store.load()
        ballFile.apply { parentFile.mkdirs() }.writeText(outside)
        store.save(ball)
        assertEquals(listOf("Ball"), store.takeOverwritten().map { it.name })
    }

    @Test
    fun aFileFixedOutsideIsKeptToo() {
        ballFile.apply { parentFile.mkdirs() }.writeText("{")
        store.load()
        ballFile.writeText(outside)
        store.save(ball)
        assertEquals(outside, File(root, store.takeOverwritten().single().keptPath).readText())
    }

    @Test
    fun aFileHoldingWhatIsWrittenOrDifferingOnlyInLineBreaksIsNoChange() {
        store.save(ball)
        store.load()
        ballFile.writeText(ballFile.readText().replace("\n", "\r\n"))
        store.save(ball.copy(width = 2f))
        val written = ballFile.readText()
        store.save(ball.copy(width = 3f))
        ballFile.writeText(written)
        store.save(ball.copy(width = 2f))
        assertEquals(emptyList(), store.takeOverwritten())
    }

    @Test
    fun aCustomBlockChangedOutsideIsKeptToo() {
        val wobble = EventDefinition(EventType.CUSTOM_BLOCK, name = "wobble")
        store.saveDefinition(DefinitionKinds.PROJECT_BLOCKS, wobble)
        store.load()
        val changed = """{ "type": "customBlock", "name": "wobble", "parameters": [] }"""
        val file = File(root, ".kubriko/blocks/wobble.json")
        file.writeText(changed)
        store.saveDefinition(DefinitionKinds.PROJECT_BLOCKS, wobble)
        file.writeText(changed)
        store.deleteDefinition(DefinitionKinds.PROJECT_BLOCKS, "wobble")
        assertEquals(listOf("1-wobble.json", "2-wobble.json"), store.takeOverwritten().map { it.keptPath.substringAfterLast('/') })
    }

    @Test
    fun onlyTheLastTwentyAreKept() {
        store.save(ball)
        store.load()
        repeat(23) { index ->
            ballFile.writeText("""{ "name": "Ball", "width": ${100 + index} }""")
            store.save(ball)
        }
        val kept = File(root, ".kubriko/local/overwritten").list().orEmpty().map { it.substringBefore('-').toInt() }.sorted()
        assertEquals((4..23).toList(), kept)
    }
}
