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

import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Descriptions
import com.pandulapeter.kubrikoCreator.commands.ReadCommand
import com.pandulapeter.kubrikoCreator.schema.Description
import com.pandulapeter.kubrikoCreator.template.LineDiff
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

public object GetCodeConversion : ReadCommand<GetCodeConversion.Input> {
    override val name: String = "get_code_conversion"
    override val description: String = "Shows what converting an Actor type to hand-written Kotlin changes, without changing anything. Show it, then " +
        "pass its changeId to convert_to_code."
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType)

    override suspend fun read(context: CommandContext, input: Input): CommandOutcome = when (val conversion = context.codeConversionOf(input.actorType)) {
        is CodeConversion.Refused -> CommandOutcome.Rejected(conversion.rejection)
        is CodeConversion.Proposed -> CommandOutcome.Success(conversionJson(conversion))
    }

    private fun conversionJson(conversion: CodeConversion.Proposed): JsonObject = buildJsonObject {
        put("changeId", conversion.id)
        put("canBeUndone", false)
        putJsonArray("created") { conversion.changes.filter { it.isNew }.forEach { add(it.path) } }
        putJsonArray("changes") {
            conversion.changes.filter { !it.isNew && it.after != null }.forEach { file ->
                add(
                    buildJsonObject {
                        put("path", file.path)
                        put("diff", LineDiff.withContext(LineDiff.of(file.before, file.after.orEmpty())).joinToString("\n") { line -> line?.let { it.kind.prefix + it.text } ?: "…" })
                    },
                )
            }
        }
        putJsonArray("deleted") { conversion.changes.filter { it.after == null }.forEach { add(it.path) } }
        putJsonArray("byHand") { conversion.byHand.forEach { add(it) } }
        putJsonArray("importsToChange") { conversion.importsToChange.forEach { add(it) } }
    }

    @Serializable
    public data class Input(
        @Description(Descriptions.TYPE_NAME)
        @SerialName("actorType") val actorType: String,
    )
}
