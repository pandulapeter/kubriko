/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.blockTypesController
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.resources.CreateSprite
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.test.runTest
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DrawingActorAsNewSpriteTest {

    @Test
    fun imagesTheGameCouldNotReadAreLeftOutAndSaid() = runTest {
        val root = testDirectory()
        val chosen = testDirectory()
        val resources = File(root, "src/commonMain/composeResources")
        var scanned = SpriteFiles()
        val ball = ActorTypeDefinition("Ball", width = 100f, height = 100f)
        val reported = mutableListOf<ConsoleEntry>()
        val context = commandContext(
            blockTypes = blockTypesController(ball),
            rootDirectory = root,
            audioFiles = AudioFiles(),
            scannedSpriteFiles = { scanned },
            rescan = { scanned = SpriteFiles(resources.resolve("drawable").listFiles().orEmpty().associateBy { "drawable/${it.name}" }) },
            report = { reported += it },
        )
        val commands = CommandExecutor(context, testScope())
        val notes = File(chosen, "notes.png").apply { writeText("not a picture") }
        val gone = File(chosen, "gone.png")
        val images = listOf("red.png", "blue.png").map { name -> File(chosen, name).also { ImageIO.write(BufferedImage(8, 6, BufferedImage.TYPE_INT_ARGB), "png", it) } }
        assertNull(context.drawingActorAsAddedSprites("Ball", listOf(notes)))
        reported.clear()
        commands.dispatch(context.drawingActorAsAddedSprites("Ball", listOf(notes, images[0], gone, images[1]))!!)
        testScheduler.advanceUntilIdle()
        assertEquals(
            listOf<ConsoleEntry>(
                ConsoleEntry.Status(CommandProblem.RESOURCE_CONTENT_MISMATCH, isError = true, arguments = listOf(notes.path, "png")),
                ConsoleEntry.Status(CommandProblem.RESOURCE_SOURCE_UNREADABLE, isError = true, arguments = listOf(gone.path)),
            ),
            reported,
        )
        assertEquals(setOf("drawable/red.png", "drawable/blue.png"), scanned.files.keys)
        assertEquals("drawable/red.png", context.blockTypes!!.actorType("Ball")!!.sprite)
        assertEquals(1, commands.history.value.undoable.size)
        commands.undo()
        testScheduler.advanceUntilIdle()
        assertEquals(emptyList(), resources.resolve("drawable").listFiles().orEmpty().toList())
        assertEquals(ball, context.blockTypes!!.actorType("Ball"))
    }

    @Test
    fun anActorTypeIsDrawnAsASpriteMadeInTheSameStep() = runTest {
        val root = testDirectory()
        val path = "drawable/ball.png"
        val file = File(root, "src/commonMain/composeResources/$path")
        var scanned = SpriteFiles()
        val ball = ActorTypeDefinition("Ball", width = 100f, height = 100f)
        val context = commandContext(
            blockTypes = blockTypesController(ball),
            rootDirectory = root,
            audioFiles = AudioFiles(),
            scannedSpriteFiles = { scanned },
            rescan = { scanned = if (file.exists()) SpriteFiles(mapOf(path to file)) else SpriteFiles() },
        )
        val commands = CommandExecutor(context, testScope())
        commands.dispatch(drawingActorAsNewSprite("Ball", path, listOf(Invocation(CreateSprite, CreateSprite.Input(path, width = 16, height = 24)))))
        testScheduler.advanceUntilIdle()
        assertTrue(file.exists())
        assertEquals(ball.copy(sprite = path, width = 16f, height = 24f), context.blockTypes!!.get("Ball"))
        assertEquals(1, commands.history.value.undoable.size)
        commands.undo()
        testScheduler.advanceUntilIdle()
        assertFalse(file.exists())
        assertEquals(ball, context.blockTypes!!.get("Ball"))
    }
}
