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
import java.io.IOException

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
        val keys = input.entries.keys
        change(
            context = context,
            keys = keys,
            changeXcodeProject = { if (GameIdentity.APPLICATION_ID in keys) restoreApplicationIdLines(input.xcodeLines) else emptyList() },
        ) { text ->
            val restored = input.entries.entries.fold(text) { result, (key, entry) -> GradleProperties.withEntry(result, key, entry) }
            val isAnyAddedOrRemoved = input.entries.any { (key, entry) -> (entry == null) != (GradleProperties.entryOf(text, key) == null) }
            if (isAnyAddedOrRemoved && endOf(text, keys) == input.endLeft) GradleProperties.withEnding(restored, input.ending) else restored
        }
    }

    /**
     * Makes [change] to the text of `gradle.properties`, setting or taking away [keys], and [changeXcodeProject], which
     * returns the lines it found ([GameTargets.applicationIdLines]), or neither if one can't be written. Blocks.
     *
     * @return The change made, whose undo puts back what the write found, rather than anything read before it.
     */
    fun change(context: CommandContext, keys: Collection<String>, changeXcodeProject: GameTargets.() -> List<String>, change: (String) -> String): Applied {
        val targets = context.buildFiles.targets
        return try {
            context.editing(listOf(GradlePropertiesFile.NAME, GameTargets.APPLICATION_ID_PATH)) { changeFiles(context, keys, targets, changeXcodeProject, change) }
        } catch (exception: IOException) {
            Applied.failed(exception)
        }
    }

    private fun changeFiles(context: CommandContext, keys: Collection<String>, targets: GameTargets?, changeXcodeProject: GameTargets.() -> List<String>, change: (String) -> String): Applied {
        var before = ""
        var after = ""
        GradlePropertiesFile.update(context.project.rootDirectory) { text ->
            before = text
            change(text).also { after = it }
        }
        val undoing = Input(
            entries = keys.associateWith { GradleProperties.entryOf(before, it) },
            ending = GradleProperties.endingOf(before),
            endLeft = endOf(after, keys),
            xcodeLines = targets?.changeXcodeProject().orEmpty(),
        )
        return Applied(inverse = Invocation(RestoreProjectSettings, undoing))
    }

    /**
     * What [text] ends with: its last line that sets none of [keys], and what follows its last line, which tell whether
     * anything was added there since. Those of [keys] don't count, since steps merged into one leave them otherwise than the
     * first of them did.
     */
    private fun endOf(text: String, keys: Collection<String>): Pair<String, String> {
        val others = keys.fold(text) { result, key -> GradleProperties.withEntry(result, key, null) }
        return others.lines().lastOrNull { it.isNotBlank() }.orEmpty() to GradleProperties.endingOf(text)
    }

    /**
     * @param entries The lines that set each key ([GradleProperties.entryOf]), null for one that isn't set, in the order they
     *   are added in.
     * @param ending What the file ends with ([GradleProperties.endingOf]), for when a key is added or taken away.
     * @param endLeft What the undone change left the file ending with ([endOf]): once it ends otherwise, the end is the user's,
     *   and [ending] isn't put back.
     * @param xcodeLines The lines the Xcode project names the application ID in ([GameTargets.applicationIdLines]), if it is
     *   among [entries].
     */
    data class Input(
        val entries: Map<String, String?>,
        val ending: String,
        val endLeft: Pair<String, String>,
        val xcodeLines: List<String>,
    )
}
