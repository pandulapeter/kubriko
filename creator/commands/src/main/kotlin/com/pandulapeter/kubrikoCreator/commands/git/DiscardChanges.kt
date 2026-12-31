/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.git

import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.git.GitState
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.File

@OptIn(EditorMutation::class)
public object DiscardChanges : WriteCommand<DiscardChanges.Input> {
    override val name: String = "discard_changes"
    override val inputSerializer: KSerializer<Input> = Input.serializer()
    override val isDestructive: Boolean = true

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.VersionControl

    override fun validate(context: CommandContext, input: Input): Rejection? = when (val state = context.git.state.value) {
        GitState.Loading, GitState.NoRepository -> Rejection(CommandProblem.NO_REPOSITORY)
        is GitState.Ready -> {
            val changedPaths = state.changes.flatMap { it.paths }.toSet()
            if (state.isSigning) Rejection(CommandProblem.COMMIT_BEING_SIGNED) else input.paths.firstOrNull { it !in changedPaths }?.let { Rejection(CommandProblem.CHANGE_MISSING, it) }
        }
    }

    override fun retainedBytes(input: Input): Long = retainedBytesOf(input)

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        context.awaitWrites { return Applied.failed(it) }
        context.git.discard(input.paths).rejection()?.let { return Applied.failed(it) }
        input.paths.forEach { context.scenes.ownWrites.recordForWatcher(File(context.project.rootDirectory, it)) }
        context.reloadTypes()
        // Even where no definition was discarded, which reading them again wouldn't tell.
        context.blockTypes?.run { if (input.paths.any { codeLocation?.isGenerated(it) == true }) regenerate() }
        return Applied(inverse = null, isRewritingFiles = true, rewrittenPaths = input.paths.toSet())
    }

    @Serializable
    public data class Input(
        @SerialName("paths") val paths: List<String>,
    ) {
        init {
            require(paths.isNotEmpty()) { "Discarding changes needs at least one file." }
        }
    }
}
