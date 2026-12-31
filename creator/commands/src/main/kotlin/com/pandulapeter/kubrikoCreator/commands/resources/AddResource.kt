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

import com.pandulapeter.kubrikoCreator.actors.ResourceKind
import com.pandulapeter.kubrikoCreator.actors.SoundFormat
import com.pandulapeter.kubrikoCreator.actors.SoundProblem
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.ReplaceFiles
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.folders.removingAudioFoldersMade
import com.pandulapeter.kubrikoCreator.commands.screenplay.projectPathOf
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File
import java.io.IOException

@OptIn(EditorMutation::class)
public object AddResource : WriteCommand<AddResource.Input> {
    override val name: String = "add_resource"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget = context.resourceTarget(input.path)

    override fun targets(context: CommandContext, input: Input): Set<CommandTarget> = context.resourceTargets(input.path)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateNewResource(input.path) ?: run {
        val extension = File(input.file).extension
        if (extension.equals(input.path.substringAfterLast('.'), ignoreCase = true)) null else Rejection(CommandProblem.RESOURCE_SOURCE_EXTENSION, input.file, extension)
    }

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied =
        context.removingAudioFoldersMade(input.path) { change(context, input) }

    private suspend fun change(context: CommandContext, input: Input): Applied {
        val failure = withContext(context.ioDispatcher) {
            val bytes = bytesOf(input.file)
            sourceProblem(input.file, bytes) ?: when {
                context.resourceFilesOnDisk().isTaken(input.path) -> Rejection(CommandProblem.RESOURCE_TAKEN, input.path)
                else -> {
                    ReplaceFiles.writeNew(context, context.projectPathOf(File(context.scenes.resourcesDirectory, input.path)), checkNotNull(bytes))
                    context.reportSoundProblems(input.path)
                    null
                }
            }
        }
        return if (failure == null) Applied(inverse = Invocation(DeleteResource, DeleteResource.Input(input.path, keepsUsages = true))) else Applied.failed(failure)
    }

    /**
     * Says in the console why Android doesn't play all of the sound added at [path]: the game still does elsewhere.
     */
    private fun CommandContext.reportSoundProblems(path: String) {
        if (ResourceKind.of(path) != ResourceKind.SOUND) return
        val format = SoundFormat.of(File(scenes.resourcesDirectory, path)) ?: return
        format.problems.forEach { problem ->
            val (reason, arguments) = when (problem) {
                SoundProblem.SAMPLE_RATE -> CommandProblem.RESOURCE_SAMPLE_RATE to listOf(format.sampleRate, SoundFormat.MAXIMUM_SAMPLE_RATE)
                SoundProblem.LENGTH -> CommandProblem.RESOURCE_SOUND_LENGTH to listOf(format.secondsText, format.secondsOnAndroidText)
            }
            report(ConsoleEntry.Status(reason, isError = true, arguments = listOf(path) + arguments.map { it.toString() }))
        }
    }

    /**
     * Why the game couldn't read [file], or null if it can be added.
     */
    internal suspend fun problemOf(context: CommandContext, file: File): Rejection? = withContext(context.ioDispatcher) { sourceProblem(file.path, bytesOf(file.path)) }

    private fun bytesOf(file: String): ByteArray? = try {
        File(file).readBytes()
    } catch (_: IOException) {
        null
    }

    private fun sourceProblem(file: String, bytes: ByteArray?): Rejection? {
        val extension = File(file).extension.lowercase()
        return when {
            bytes == null -> Rejection(CommandProblem.RESOURCE_SOURCE_UNREADABLE, file)
            !ResourceKind.isContentOf(bytes, extension) -> Rejection(CommandProblem.RESOURCE_CONTENT_MISMATCH, file, extension)
            else -> null
        }
    }

    @Serializable
    public data class Input(
        @SerialName("file") val file: String,
        @SerialName("path") val path: String,
    )
}
