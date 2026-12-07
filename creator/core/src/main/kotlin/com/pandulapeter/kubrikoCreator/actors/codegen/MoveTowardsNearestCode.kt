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
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.NORMALIZED_IMPORT
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.REMOVED_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.SCENE_OFFSET_IMPORT

/**
 * The code of the Move towards the nearest Block.
 */
internal object MoveTowardsNearestCode {

    /**
     * Moving towards the nearest Actor of the type an Actor type reference Property names, which the registry finds while
     * the game runs. Its locals start with an underscore, which no Property's name does, so the values still read the
     * Properties.
     */
    private fun moveTowardsNearestOfPropertyCode(block: BlockDefinition.MoveTowardsNearest, type: ActorTypeValue.Property, scope: BlockScope): BlockCode {
        val name = ActorTypeValueCode.nameExpression(type, scope) ?: return BlockCode(listOf("// Choose an Actor type for this Block."))
        return BlockCode(
            lines = listOf(
                "run {",
                "    val _speed = ${NumberValueCode.float(block.speed, scope)}",
                "    val _nearest = ${ActorTypeValueCode.nearestCall("actorManager.allActors.value", name, "this")}",
                "    if (_nearest != null) velocity = (_nearest.body.position - body.position).normalized() * _speed",
                "}",
            ),
            needs = setOf(BlockNeed.MOVEMENT, BlockNeed.ACTOR_MANAGER),
            imports = setOf(NORMALIZED_IMPORT, SCENE_OFFSET_IMPORT),
        )
    }

    /**
     * The speed is read first, while no local of the Block is in scope yet, so a Property named like one of them is
     * still the Property.
     */
    fun of(block: BlockDefinition.MoveTowardsNearest, scope: BlockScope): BlockCode {
        val actorType = when (val type = block.actorType) {
            is ActorTypeValue.Fixed -> type.name.takeIf { it in scope.actorTypeNames }
            is ActorTypeValue.Property -> return moveTowardsNearestOfPropertyCode(block, type, scope)
        } ?: return BlockCode(listOf("// Choose an Actor type for this Block."))
        val actorClass = scope.classOf(actorType)
        return BlockCode(
            lines = listOf(
                "run {",
                "    val speed = ${NumberValueCode.float(block.speed, scope)}",
                "    val actors = ${ActorListsCode.callOf(actorType, "actorManager.allActors.value")}",
                "    var nearest: $actorClass? = null",
                "    var nearestDistanceSquared = Float.MAX_VALUE",
                "    for (index in actors.indices) {",
                "        val candidate = actors[index]",
                "        if (${if (scope.mayBeThis(actorType)) "candidate === this || " else ""}candidate.$REMOVED_FIELD) continue",
                "        val offset = candidate.body.position - body.position",
                "        val distanceSquared = offset.x.raw * offset.x.raw + offset.y.raw * offset.y.raw",
                "        if (distanceSquared < nearestDistanceSquared) {",
                "            nearest = candidate",
                "            nearestDistanceSquared = distanceSquared",
                "        }",
                "    }",
                "    if (nearest != null) velocity = (nearest.body.position - body.position).normalized() * speed",
                "}",
            ),
            needs = setOf(BlockNeed.MOVEMENT, BlockNeed.ACTOR_MANAGER),
            imports = setOf(NORMALIZED_IMPORT, SCENE_OFFSET_IMPORT),
        )
    }
}
