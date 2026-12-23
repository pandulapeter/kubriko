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

import com.pandulapeter.kubrikoCreator.actors.HexColorSerializer
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.ReplaceFiles
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.project.allOrNothing
import com.pandulapeter.kubrikoCreator.sprites.SpritePalette
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File
import java.io.IOException

@OptIn(EditorMutation::class)
public object SetPalette : WriteCommand<SetPalette.Input> {
    override val name: String = "set_palette"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.File(SpritePalette.FILE)

    override fun validate(context: CommandContext, input: Input): Rejection? = when {
        input.colors.size > MAXIMUM_COLORS -> Rejection(SpriteProblem.PALETTE_TOO_LARGE, MAXIMUM_COLORS.toString())
        else -> null
    }

    override fun retainedBytes(input: Input): Long = 0

    /**
     * Undone by putting the files back, since the user may have written the palette in a way Kubriko Creator wouldn't, or can't
     * read, which writing it sets aside.
     */
    override suspend fun apply(context: CommandContext, input: Input): Applied = withContext(context.ioDispatcher) {
        val previous = context.paletteFiles()
        try {
            context.scenes.ownWrites.allOrNothing(previous.keys.map { File(context.project.rootDirectory, it) }) { context.palette.set(input.colors.distinct()) }
        } catch (exception: IOException) {
            return@withContext Applied.failed(Rejection(SpriteProblem.PALETTE_NOT_WRITTEN, exception.message ?: exception.toString()))
        }
        val changed = context.paletteFiles().let { now -> previous.filter { (path, bytes) -> !now[path].contentEquals(bytes) } }
        if (changed.isEmpty()) Applied(inverse = null, isUnchanged = true) else Applied(inverse = Invocation(ReplaceFiles, ReplaceFiles.Input(changed)))
    }

    private fun CommandContext.paletteFiles(): Map<String, ByteArray?> =
        listOf(SpritePalette.FILE, SpritePalette.SET_ASIDE_FILE).associateWith { path -> File(project.rootDirectory, path).takeIf { it.isFile }?.readBytes() }

    private const val MAXIMUM_COLORS = 64

    @Serializable
    public data class Input(
        @SerialName("colors") val colors: List<@Serializable(with = HexColorSerializer::class) Long>,
    )
}
