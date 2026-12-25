/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.fixedName

/**
 * The code of the Block adding an Actor. The Properties it gives values get them before the Actor is added, so the new Actor's
 * own Events never see it without them. Both lambdas' parameters start with an underscore, which no Property's name does, so
 * what is inside them still reads the Properties of the type whose Block it is.
 */
internal object AddActorCode {
    private const val METADATA = "_metadata"
    private const val ADDED = "_added"

    fun of(block: BlockDefinition.AddActor, scope: BlockScope): BlockCode {
        val isActor = scope.kind == BlockTypeKind.ACTOR
        val position = if (isActor) BlockCodeGenerator.placementCode(block.x, block.y, block.isRelative, scope) else BlockCodeGenerator.offsetCode(block.x, block.y, scope)
        val arguments = argumentsOf(block, scope)
        val lines = when (val type = block.actorType) {
            is ActorTypeValue.Fixed -> type.name.takeIf { scope.actorTypeOf(it) != null }?.let {
                val values = arguments.map { argument -> "$ADDED.${argument.parameter} = ${CustomBlockCallCode.argumentExpression(argument, scope)}" }
                if (CastCode.isMember(it, scope)) return@let CastCode.addLines(it, position, scope, ADDED, values)
                val added = "actorManager.add($it.metadata.instantiate($position).restore()"
                if (arguments.isEmpty()) {
                    listOf("$added)")
                } else {
                    listOf("$added.also { $ADDED ->") + values.map { value -> "    $value" } + "})"
                }
            }
            is ActorTypeValue.Property -> ActorTypeValueCode.nameExpression(type, scope)?.let { name ->
                val added = "$METADATA.instantiate($position).restore()"
                listOf("${ActorTypeValueCode.metadataCall(name)}?.let { $METADATA -> ${if (scope.cast.isEmpty()) "actorManager.add($added)" else "${CastCode.FIELD}.bring($added)?.let { actorManager.add(it) }"} }")
            }
        } ?: return BlockCode(listOf("// Choose an Actor type for this Block."))
        return BlockCode(
            lines = lines,
            needs = setOfNotNull(BlockNeed.ACTOR_MANAGER, BlockNeed.CAST.takeIf { (block.actorType is ActorTypeValue.Property && scope.cast.isNotEmpty()) || CastCode.isMember(block.actorType.fixedName, scope) }),
            imports = setOfNotNull(
                BlockCodeGenerator.SCENE_OFFSET_IMPORT,
                BlockCodeGenerator.SCENE_UNIT_EXTENSION_IMPORT.takeUnless { isActor },
                ColorValueCode.IMPORT.takeIf { arguments.any { it is BlockArgument.Color } },
            ),
        )
    }

    /**
     * What [block] gives Properties the new Actor has, each once.
     */
    private fun argumentsOf(block: BlockDefinition.AddActor, scope: BlockScope): List<BlockArgument> {
        val properties = scope.propertiesOfNew(block)
        return block.arguments.filter { argument -> properties.any { it.name == argument.parameter && PropertyKind.of(it) == argument.kind } }.distinctBy { it.parameter }
    }
}
