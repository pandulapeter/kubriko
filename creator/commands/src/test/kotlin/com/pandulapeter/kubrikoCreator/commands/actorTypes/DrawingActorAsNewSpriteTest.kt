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
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.blockTypesController
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.resources.CreateSprite
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DrawingActorAsNewSpriteTest {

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
