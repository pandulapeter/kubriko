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

import com.pandulapeter.kubrikoCreator.actors.GeneratedNames
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorTypeCodeGenerator
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Throws away the changes made by hand to one of the generated files every project has ([GeneratedNames.ALL]), as
 * [DiscardChangesMadeByHand] does to a type's, so that Kubriko Creator updates it again.
 */
@OptIn(EditorMutation::class)
public object DiscardGeneratedFileChanges : WriteCommand<DiscardGeneratedFileChanges.Input> {
    override val name: String = "discard_generated_file_changes"
    override val inputSerializer: KSerializer<Input> = Input.serializer()
    override val isDestructive: Boolean = true

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.File("${context.blockTypes?.codeLocation?.directoryOf(ActorTypeCodeGenerator.GENERATED_PACKAGE).orEmpty()}/${input.file}.kt")

    override fun validate(context: CommandContext, input: Input): Rejection? = when {
        context.blockTypes == null -> Rejection(CommandProblem.NO_ACTOR_TYPES)
        input.file !in GeneratedNames.ALL -> Rejection(CommandProblem.NOT_A_GENERATED_FILE, input.file)
        input.file !in context.requireBlockTypes.supportFilesChangedByHand.value -> Rejection(CommandProblem.NOT_CHANGED_BY_HAND, input.file)
        else -> context.validateGeneratesCode()
    }

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        context.requireBlockTypes.discardChangesMadeByHand(input.file)
        return Applied(inverse = null)
    }

    @Serializable
    public data class Input(
        @SerialName("file") val file: String,
    )
}
