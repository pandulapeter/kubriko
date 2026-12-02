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

import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandRegistry
import com.pandulapeter.kubrikoCreator.commands.InputProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.ReadCommand
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.usagesOf
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

public object CheckChange : ReadCommand<CheckChange.Input> {
    override val name: String = "check_change"
    override val description: String = "Tells whether a write tool would accept the given arguments, changing nothing: the rejection it would give, or that it would be " +
        "accepted, with what a delete would clean up. For a change built from many parts, checked before making it."
    override val inputSerializer: KSerializer<Input> = Input.serializer()
    private val json = Json { ignoreUnknownKeys = false }

    override suspend fun read(context: CommandContext, input: Input): CommandOutcome {
        val command = CommandRegistry.editor[input.tool] ?: return CommandOutcome.Rejected(CommandRegistry.editor.missing(input.tool))
        if (command !is WriteCommand<*>) return CommandOutcome.Rejected(Rejection(CommandProblem.NOT_A_CHANGE, input.tool))
        context.rejectChanges()?.let { return CommandOutcome.Rejected(it) }
        return check(context, command, input.arguments)
    }

    private suspend fun <I> check(context: CommandContext, command: WriteCommand<I>, arguments: JsonObject): CommandOutcome {
        val decoded = try {
            json.decodeFromJsonElement(command.inputSerializer, arguments)
        } catch (exception: SerializationException) {
            return CommandOutcome.Rejected(Rejection(CommandProblem.INPUT_INVALID, InputProblem.describe(json, command.inputSerializer, arguments, exception)))
        } catch (exception: IllegalArgumentException) {
            return CommandOutcome.Rejected(Rejection(CommandProblem.INPUT_INVALID, InputProblem.describe(json, command.inputSerializer, arguments, exception)))
        }
        (command.validate(context, decoded) ?: command.validateByAi(context, decoded))?.let { return CommandOutcome.Rejected(it) }
        val usages = Invocation(command, decoded).deletedSubject?.let { context.usagesOf(it) }.orEmpty()
        return CommandOutcome.Success(JsonPrimitive(if (usages.isEmpty()) ACCEPTED else ACCEPTED + USAGES + usages.joinToString("\n")))
    }

    private const val ACCEPTED = "It would be accepted."
    private const val USAGES = " What refers to what it deletes, and what deleting it would do there:\n"

    @Serializable
    public data class Input(
        @Description("The name of the write tool, like add_block.")
        @SerialName("tool") val tool: String,
        @Description("The arguments the write tool would be called with.")
        @SerialName("arguments") val arguments: JsonObject,
    )
}
