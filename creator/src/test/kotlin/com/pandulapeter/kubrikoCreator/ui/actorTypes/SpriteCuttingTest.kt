/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.blockTypesController
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.sprites.SpriteSheet
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import java.awt.image.BufferedImage
import java.io.File
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * A sprite cut into frames in the type editor, with the commands applied for real.
 */
class SpriteCuttingTest {
    private val sheet = SpriteSheet(frameWidth = 16, frameHeight = 16, frameCount = 4, framesPerRow = 4, framesPerSecond = 8f)
    private val bat = ActorTypeDefinition("Bat", sprite = "drawable/bat.png", width = 64f, height = 16f)

    private fun TestScope.context(): CommandContext {
        val root = testDirectory()
        val image = File(root, "src/commonMain/composeResources/drawable/bat.png").also { it.parentFile.mkdirs() }
        ImageIO.write(BufferedImage(64, 16, BufferedImage.TYPE_INT_ARGB), "png", image)
        return commandContext(
            blockTypes = blockTypesController(bat),
            rootDirectory = root,
            spriteFiles = SpriteFiles(mapOf("drawable/bat.png" to image)),
            audioFiles = AudioFiles(),
        ).also { it.spriteFolders.refresh() }
    }

    private fun CommandContext.bat() = blockTypes!!.get("Bat") as ActorTypeDefinition

    private val CommandContext.sheets get() = spriteFolders.state.value.sheets

    @Test
    fun cuttingASpriteAndResizingTheTypeIsOneStepToUndo() = runTest {
        val context = context()
        val commands = CommandExecutor(context, testScope())
        BlockTypeEditorActions(bat, commands::dispatch, commands::dispatchIfValid).setSpriteSheet("drawable/bat.png", sheet, newSize = 16f to 16f)
        testScheduler.advanceUntilIdle()
        assertEquals(mapOf("bat" to sheet), context.sheets)
        assertEquals(bat.copy(width = 16f), context.bat())
        assertEquals(1, commands.history.value.undoable.size)
        commands.undo()
        testScheduler.advanceUntilIdle()
        assertEquals(emptyMap(), context.sheets)
        assertEquals(bat, context.bat())
    }

    @Test
    fun aCutThatFailsLeavesTheSize() = runTest {
        val context = context()
        val commands = CommandExecutor(context, testScope())
        BlockTypeEditorActions(bat, commands::dispatch, commands::dispatchIfValid).setSpriteSheet("drawable/bat.png", sheet.copy(frameWidth = 32), newSize = 32f to 16f)
        testScheduler.advanceUntilIdle()
        assertEquals(emptyMap(), context.sheets)
        assertEquals(bat, context.bat())
        assertEquals(0, commands.history.value.undoable.size)
    }
}
