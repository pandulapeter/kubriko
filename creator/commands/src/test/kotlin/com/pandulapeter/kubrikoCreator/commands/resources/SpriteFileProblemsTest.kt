/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.resources

import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.sprites.SpritePalette
import com.pandulapeter.kubrikoCreator.sprites.pixels.PixelImage
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * Sprites whose files aren't what they were when Kubriko Creator last looked, ones too large for what is asked, and a palette
 * that can't be written.
 */
@OptIn(EditorMutation::class)
class SpriteFileProblemsTest {

    private fun TestScope.contextWith(sprite: ByteArray): CommandContext {
        val root = testDirectory()
        val file = File(root, "src/commonMain/composeResources/drawable/ship.png").apply { parentFile.mkdirs() }
        file.writeBytes(sprite)
        return commandContext(rootDirectory = root, spriteFiles = SpriteFiles(mapOf("drawable/ship.png" to file)))
    }

    private fun imageOf(width: Int, colors: Int) = PixelImage(width, 1, IntArray(width) { 0xFF000000.toInt() + it % colors }).toPng()

    @Test
    fun aFileThatIsNoImageIsNeitherReadNorChanged() = runTest {
        val content = "not an image".toByteArray()
        val context = contextWith(content)
        val rejection = Rejection(SpriteProblem.SPRITE_UNREADABLE, "drawable/ship.png")
        assertEquals(CommandOutcome.Rejected(rejection), ReadSprite.read(context, ReadSprite.Input("drawable/ship.png")))
        assertEquals(rejection, EditSprite.apply(context, EditSprite.Input("drawable/ship.png", EditSprite.Operation.Flip())).failure)
        assertEquals(content.toList(), context.spriteImageFile("drawable/ship.png").readBytes().toList())
    }

    @Test
    fun aSpriteIsReadAsRowsOnlyWhileItIsSmallAndEveryColorHasALetter() = runTest {
        suspend fun outcomeOf(width: Int, colors: Int, asRows: Boolean = true) = ReadSprite.read(contextWith(imageOf(width, colors)), ReadSprite.Input("drawable/ship.png", asRows = asRows))
        val tooLarge = CommandOutcome.Rejected(Rejection(SpriteProblem.SPRITE_TOO_LARGE_FOR_ROWS, "128", "62"))
        assertIs<CommandOutcome.Success>(outcomeOf(width = 128, colors = 62))
        assertEquals<CommandOutcome>(tooLarge, outcomeOf(width = 129, colors = 1))
        assertEquals<CommandOutcome>(tooLarge, outcomeOf(width = 128, colors = 63))
        assertIs<CommandOutcome.Success>(outcomeOf(width = 129, colors = 63, asRows = false))
    }

    @Test
    fun aPaletteThatCantBeWrittenStaysAsItWas() = runTest {
        val context = commandContext()
        File(context.project.rootDirectory, SpritePalette.FILE).parentFile.writeText("in the way of the folder")
        val applied = SetPalette.apply(context, SetPalette.Input(listOf(0xFFFF0000)))
        assertEquals(SpriteProblem.PALETTE_NOT_WRITTEN, applied.failure?.reason)
        assertEquals(emptyList(), context.palette.colors.value)
    }
}
