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
     * Moving towards the nearest Actor of the type (or the member of the cast) called [name], a Kotlin expression, which the
     * registry finds while the game runs. Its locals start with an underscore, which no Property's name does, so the values still read the
     * Properties.
     */
    private fun moveTowardsNamedCode(block: BlockDefinition.MoveTowardsNearest, name: String, scope: BlockScope): BlockCode = BlockCode(
            lines = listOf(
                "run {",
                "    val _speed = ${NumberValueCode.float(block.speed, scope)}",
                "    val _nearest = ${ActorTypeValueCode.nearestCall(name, "this")}",
                "    if (_nearest != null) velocity = (_nearest.body.position - body.position).normalized() * _speed",
                "}",
            ),
            needs = setOf(BlockNeed.MOVEMENT) + ActorTypeValueCode.needs,
            imports = setOf(NORMALIZED_IMPORT, SCENE_OFFSET_IMPORT),
        )

    /**
     * Its locals start with an underscore, which no Property's name does, so the speed still reads the Properties.
     */
    fun of(block: BlockDefinition.MoveTowardsNearest, scope: BlockScope): BlockCode {
        val actorType = when (val type = block.actorType) {
            is ActorTypeValue.Fixed -> if (CastCode.isMember(type.name, scope)) return moveTowardsNamedCode(block, BlockCodeGenerator.stringLiteral(type.name), scope) else type.name.takeIf { it in scope.actorTypeNames }
            is ActorTypeValue.Property -> ActorTypeValueCode.nameExpression(type, scope)?.let { return moveTowardsNamedCode(block, it, scope) }
        } ?: return BlockCode(listOf("// Choose an Actor type for this Block."))
        val actorClass = scope.classOf(actorType)
        return BlockCode(
            lines = listOf(
                "run {",
                "    val _speed = ${NumberValueCode.float(block.speed, scope)}",
                "    val _actors = ${ActorListsCode.of(actorClass)}",
                "    var _nearest: $actorClass? = null",
                "    var _nearestDistanceSquared = Float.MAX_VALUE",
                "    for (_index in _actors.indices) {",
                "        val _candidate = _actors[_index]",
                "        if (${if (scope.mayBeThis(actorType)) "_candidate === this || " else ""}_candidate.$REMOVED_FIELD) continue",
                "        val _offset = _candidate.body.position - body.position",
                "        val _distanceSquared = _offset.x.raw * _offset.x.raw + _offset.y.raw * _offset.y.raw",
                "        if (_distanceSquared < _nearestDistanceSquared) {",
                "            _nearest = _candidate",
                "            _nearestDistanceSquared = _distanceSquared",
                "        }",
                "    }",
                "    if (_nearest != null) velocity = (_nearest.body.position - body.position).normalized() * _speed",
                "}",
            ),
            needs = setOf(BlockNeed.MOVEMENT, BlockNeed.ACTOR_LISTS),
            imports = setOf(NORMALIZED_IMPORT, SCENE_OFFSET_IMPORT),
        )
    }
}
