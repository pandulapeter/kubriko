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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.customBlocks
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Descriptions
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.foundation.englishWith
import com.pandulapeter.kubrikoCreator.foundation.writeTextAtomically
import com.pandulapeter.kubrikoCreator.project.withLineBreaksOf
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import java.io.IOException

/**
 * Turns a block-built Actor type into the user's own Kotlin, one way: its files belong to the user from then on, so it
 * can't be undone from the history; committing first (or git) brings them back.
 */
@OptIn(EditorMutation::class)
public object ConvertToCode : WriteCommand<ConvertToCode.Input> {
    override val name: String = "convert_to_code"
    override val description: String = "Converts an Actor type to hand-written Kotlin, as get_code_conversion showed. It can't be undone: ask first, and " +
        "offer to commit before."
    override val inputSerializer: KSerializer<Input> = Input.serializer()
    override val isDestructive: Boolean = true

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateType(input.actorType) ?: run {
        val blockTypes = context.requireBlockTypes
        val family = ActorTypeFamily(blockTypes.actorTypes.value)
        when {
            blockTypes.actorType(input.actorType) == null -> Rejection(CommandProblem.CONVERT_MANAGER_TYPE, input.actorType)
            family.parentOf(input.actorType) != null || family.hasChildren(input.actorType) -> Rejection(CommandProblem.CONVERT_IN_A_FAMILY, input.actorType)
            blockTypes.actorType(input.actorType)?.customBlocks?.any { it.kotlinBody } == true -> Rejection(CommandProblem.CONVERT_KOTLIN_BODY, input.actorType)
            else -> null
        }
    }

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val conversion = when (val found = context.codeConversionOf(input.actorType)) {
            is CodeConversion.Refused -> return Applied.failed(found.rejection)
            is CodeConversion.Proposed -> found
        }
        if (input.changeId != null && input.changeId != conversion.id) return Applied.failed(Rejection(CommandProblem.CONVERT_CHANGED_SINCE_SHOWN, input.actorType))
        try {
            context.requireBlockTypes.convertToCode(input.actorType)
        } catch (exception: IOException) {
            return Applied.failed(Rejection(CommandProblem.CONVERT_FAILED, input.actorType, exception.message.orEmpty()))
        }
        val serialization = conversion.serializationChange ?: return Applied(inverse = null, isRewritingFiles = true)
        return try {
            withContext(context.ioDispatcher) {
                val file = File(context.project.rootDirectory, serialization.path)
                file.writeTextAtomically(checkNotNull(serialization.after).withLineBreaksOf(file.readText()))
            }
            Applied(inverse = null, isRewritingFiles = true)
        } catch (exception: IOException) {
            // The type is code already, so the change happened: what is left is the user's to finish.
            val byHand = Rejection(CommandProblem.CONVERT_SERIALIZATION_BY_HAND, input.actorType, exception.message.orEmpty())
            context.report(ConsoleEntry.Status(byHand.reason, isError = true, arguments = byHand.arguments))
            Applied(inverse = null, isRewritingFiles = true, result = buildJsonObject { put("byHand", byHand.reason.englishWith(byHand.arguments)) })
        }
    }

    @Serializable
    public data class Input(
        @Description(Descriptions.TYPE_NAME)
        @SerialName("actorType") val actorType: String,
        @Description("The changeId get_code_conversion gave, so that only the change the user saw is made.")
        @SerialName("changeId") val changeId: String? = null,
    )
}
