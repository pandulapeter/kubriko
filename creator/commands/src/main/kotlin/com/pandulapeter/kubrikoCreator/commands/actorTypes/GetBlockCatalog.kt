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

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.JsonSchema
import com.pandulapeter.kubrikoCreator.commands.NoInput
import com.pandulapeter.kubrikoCreator.commands.ReadCommand
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.elementDescriptors
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

public object GetBlockCatalog : ReadCommand<NoInput> {
    override val name: String = "get_block_catalog"
    override val description: String = "Lists every Event an Actor type or Manager type can react to and every Block an Event can run: what each one does, " +
        "which Events allow which Blocks (a Block without allowedIn works in all; a Manager type has none with needsActor, and one that needsOther works only where there is another Actor: in collision Events, customEvent Events with a sender, and withActors sections, where onOther acts on that one, also from a Manager type), the properties of each Block, " +
        "what any number of a Block can be besides a number (numberValue), and the conditions an if Block or a text checks (condition)."
    override val inputSerializer: KSerializer<NoInput> = NoInput.serializer()
    override val readsProject: Boolean = false

    override suspend fun read(context: CommandContext, input: NoInput): CommandOutcome = CommandOutcome.Success(catalog)

    @OptIn(ExperimentalSerializationApi::class)
    public val catalog: JsonObject by lazy {
        val eventDescriptor = EventType.serializer().descriptor
        val blockDescriptors = BlockDefinition.serializer().descriptor.getElementDescriptor(1).elementDescriptors.associateBy { it.serialName }
        buildJsonObject {
            putJsonArray("events") {
                EventType.entries.forEach { eventType ->
                    add(buildJsonObject {
                        put("type", eventType.serialName)
                        put("description", eventDescriptor.getElementAnnotations(eventType.ordinal).filterIsInstance<Description>().single().text)
                        put("inActorTypes", eventType.isAvailableIn(BlockTypeKind.ACTOR))
                        put("inManagerTypes", eventType.isAvailableIn(BlockTypeKind.MANAGER))
                    })
                }
            }
            put("numberValue", JsonSchema.expanded(NumberValue.serializer().descriptor))
            put("condition", JsonSchema.expanded(ConditionDefinition.serializer().descriptor))
            putJsonArray("blocks") {
                BlockKind.entries.forEach { kind ->
                    add(buildJsonObject {
                        put("type", kind.serialName)
                        val allowedIn = EventType.entries.filter { kind.isAvailableIn(it, BlockTypeKind.ACTOR, hasOther = true) }
                        // Most Blocks work in every Event, so only the others say where, which keeps the catalog in the system prompt small.
                        if (allowedIn.size < EventType.entries.size) putJsonArray("allowedIn") { allowedIn.forEach { add(it.serialName) } }
                        if (kind.needsActor) put("needsActor", true)
                        if (kind.needsOther) put("needsOther", true)
                        put("schema", JsonSchema.of(blockDescriptors.getValue(kind.serialName)))
                    })
                }
            }
        }
    }
}
