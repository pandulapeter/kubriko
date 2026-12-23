/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.project

import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.NotATool
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.project.GameIdentity
import com.pandulapeter.kubrikoCreator.project.GradleProperties
import com.pandulapeter.kubrikoCreator.project.GradlePropertiesFile
import com.pandulapeter.kubrikoCreator.template.GameTargets
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer

/**
 * Puts the lines of `gradle.properties` that set the game's identity and settings back as they were, or takes away the ones
 * that weren't there: what undoing [SetProjectSettings] does, since the user may have written a value Kubriko Creator can't
 * read or wouldn't take, or none. Every other line stays as it is now.
 */
@OptIn(EditorMutation::class)
internal object RestoreProjectSettings : WriteCommand<RestoreProjectSettings.Input> {
    override val name = "restore_project_settings"
    override val inputSerializer: KSerializer<Input> = NotATool("RestoreProjectSettings")

    override fun target(context: CommandContext, input: Input) = CommandTarget.Project

    override fun validate(context: CommandContext, input: Input): Rejection? = null

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied = withContext(context.ioDispatcher) {
        val root = context.project.rootDirectory
        val current = currentOf(context, input.entries.keys)
        context.editing(listOf(GradlePropertiesFile.NAME, GameTargets.APPLICATION_ID_PATH)) {
            GradlePropertiesFile.update(root) { text ->
                val restored = input.entries.entries.fold(text) { result, (key, entry) -> GradleProperties.withEntry(result, key, entry) }
                val isAnyAddedOrRemoved = input.entries.any { (key, entry) -> (entry == null) != (current.entries[key] == null) }
                if (isAnyAddedOrRemoved) GradleProperties.withEnding(restored, input.ending) else restored
            }
            context.buildFiles.targets?.restoreApplicationIdLines(input.xcodeLines)
        }
        Applied(inverse = Invocation(RestoreProjectSettings, current))
    }

    /**
     * What puts [keys] back as they are now in the project of [context]. Blocks.
     */
    fun currentOf(context: CommandContext, keys: Collection<String>): Input {
        val text = GradlePropertiesFile.read(context.project.rootDirectory).orEmpty()
        return Input(
            entries = keys.associateWith { GradleProperties.entryOf(text, it) },
            ending = GradleProperties.endingOf(text),
            xcodeLines = if (GameIdentity.APPLICATION_ID in keys) context.buildFiles.targets?.applicationIdLines().orEmpty() else emptyList(),
        )
    }

    /**
     * @param entries The lines that set each key ([GradleProperties.entryOf]), null for one that isn't set, in the order they
     *   are added in.
     * @param ending What the file ends with ([GradleProperties.endingOf]), for when a key is added or taken away.
     * @param xcodeLines The lines the Xcode project names the application ID in ([GameTargets.applicationIdLines]), if it is
     *   among [entries].
     */
    data class Input(
        val entries: Map<String, String?>,
        val ending: String,
        val xcodeLines: List<String>,
    )
}
