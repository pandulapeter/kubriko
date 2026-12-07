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

import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.GeneratedNames
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.REMOVED_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.stringLiteral
import com.pandulapeter.kubrikoCreator.actors.values

/**
 * The Blocks that move the Actor towards a place ([MovingBlock]) in a routine, through one movement step of its class
 * ([BlockNeed.WALKING]) and `GeneratedMovement` (`codegen/GeneratedMovement.kt` among the resources, which Creator's own
 * tests compile and run): it sets the velocity towards the place for the frame, landing on it rather than passing it, and
 * clears it once the Actor is there. The update clears it too on a frame no moving Block ran on, so an Actor whose routine
 * ended mid-way never drifts on.
 *
 * A point is worked out as the Block starts, so a random one doesn't change while the Actor goes there, and an Actor is
 * found then and followed as it moves, each kept in fields of the routine ([fieldsOf]); one that is removed, or that isn't
 * there, ends the Block at once.
 */
internal object MovingCode {
    private const val WALK_FUNCTION = "_walkTowards"
    private const val HAS_WALKED_FIELD = "_hasWalked"
    private const val IS_WALKING_FIELD = "_isWalking"
    private const val START_FIELD = "_start"
    const val NAME = GeneratedNames.MOVEMENT

    /**
     * What sets where the Actor started as it is added ([BlockNeed.START_PLACE]).
     */
    const val START_LINE = "        $START_FIELD = body.position"

    /**
     * The update's lines, after the routines ran, that stop an Actor no moving Block moved on this frame.
     */
    val UPDATE_LINES = listOf(
        "        if (!$HAS_WALKED_FIELD && $IS_WALKING_FIELD) {",
        "            $IS_WALKING_FIELD = false",
        "            velocity = SceneOffset.Zero",
        "        }",
        "        $HAS_WALKED_FIELD = false",
    )

    /**
     * The fields the routine keeps [block], at [index] of its Blocks, in between frames: the point it goes to, or the Actor
     * it follows.
     */
    fun fieldsOf(block: MovingBlock, prefix: String, index: Int, scope: BlockScope): List<String> = when (val place = block.place) {
        is PlaceValue.Point, PlaceValue.Start -> listOf("private var ${xField(prefix, index)} = 0f", "private var ${yField(prefix, index)} = 0f")
        PlaceValue.Other, is PlaceValue.Nearest -> listOfNotNull(targetClassOf(place, scope)?.let { "private var ${targetField(prefix, index)}: $it? = null" })
    }

    /**
     * The comment [block] is where it has nowhere to go, so it takes no time: outside an Actor type, where there is no
     * other Actor, and for a type that doesn't exist or isn't chosen. Null where it has somewhere.
     */
    fun nowhereCommentOf(block: MovingBlock, scope: BlockScope): String? = when (val place = block.place) {
        is PlaceValue.Point, PlaceValue.Start -> null
        PlaceValue.Other, is PlaceValue.Nearest -> when {
            targetClassOf(place, scope) != null -> null
            place is PlaceValue.Nearest -> "// Choose an Actor type for this Block."
            else -> "// There is no other Actor here, so this Block has nowhere to go."
        }
    }

    /**
     * The lines starting [block], at [index] of the routine's Blocks, before its first frame of moving: where it goes. It
     * has somewhere to go ([nowhereCommentOf]).
     */
    fun startOf(block: MovingBlock, prefix: String, index: Int, scope: BlockScope): BlockCode = when (val place = block.place) {
        is PlaceValue.Point -> BlockCode(
            lines = listOf("${xField(prefix, index)} = ${NumberValueCode.float(place.x, scope)}", "${yField(prefix, index)} = ${NumberValueCode.float(place.y, scope)}"),
        )
        PlaceValue.Start -> BlockCode(
            lines = listOf("${xField(prefix, index)} = $START_FIELD.x.raw", "${yField(prefix, index)} = $START_FIELD.y.raw"),
            needs = setOf(BlockNeed.START_PLACE),
        )
        PlaceValue.Other -> {
            val targetClass = checkNotNull(targetClassOf(place, scope))
            val other = OtherActorCode.OTHER
            BlockCode(listOf("${targetField(prefix, index)} = " + if (targetClass == ActorTypeValueCode.POSITIONABLE) "$other as? $targetClass" else other))
        }
        is PlaceValue.Nearest -> BlockCode(
            lines = listOf("${targetField(prefix, index)} = ${ActorTypeValueCode.nearestCall(stringLiteral(place.actorType), "this")} as? ${checkNotNull(targetClassOf(place, scope))}"),
            needs = ActorTypeValueCode.needs,
        )
    }

    /**
     * The lines of [block], which has somewhere to go ([nowhereCommentOf]), waiting until the Actor is there, returning until the next frame while it isn't, then letting go
     * of the Actor it followed. Its speed is worked out on each frame.
     */
    fun waitingOf(block: MovingBlock, prefix: String, index: Int, scope: BlockScope, deltaTime: String): BlockCode {
        val speed = NumberValueCode.float(block.speed, scope)
        val needs = NumberValueCode.needsOf(block.values.numbers, scope) + BlockNeed.WALKING + BlockNeed.MOVEMENT
        return when (val place = block.place) {
            is PlaceValue.Point, PlaceValue.Start -> BlockCode(
                lines = listOf("if (!$WALK_FUNCTION(${xField(prefix, index)}, ${yField(prefix, index)}, $speed, $deltaTime)) return"),
                needs = needs,
            )
            PlaceValue.Other, is PlaceValue.Nearest -> {
                val targetClass = checkNotNull(targetClassOf(place, scope))
                val field = targetField(prefix, index)
                val isGone = if (targetClass == ActorTypeValueCode.POSITIONABLE) "it == null" else "it == null || it.$REMOVED_FIELD"
                BlockCode(
                    lines = listOf(
                        "if (!$field.let { $isGone || $WALK_FUNCTION(it.body.position.x.raw, it.body.position.y.raw, $speed, $deltaTime) }) return",
                        "$field = null",
                    ),
                    needs = needs,
                )
            }
        }
    }

    /**
     * The class the Actor [place] names is of, as the field following it holds it, or null where there is none to follow:
     * outside an Actor type, for the other Actor where there is none, and for a type that doesn't exist or isn't chosen.
     */
    private fun targetClassOf(place: PlaceValue, scope: BlockScope): String? = when {
        scope.kind != BlockTypeKind.ACTOR -> null
        place == PlaceValue.Other -> scope.otherActor?.let { other -> other.actorType?.takeIf { it in scope.actorTypeNames }?.let(scope::classOf) ?: ActorTypeValueCode.POSITIONABLE }
        place is PlaceValue.Nearest -> place.actorType.takeIf { it in scope.actorTypeNames }?.let(scope::classOf)
        else -> null
    }

    private fun xField(prefix: String, index: Int) = "${prefix}Walk${index}X"

    private fun yField(prefix: String, index: Int) = "${prefix}Walk${index}Y"

    private fun targetField(prefix: String, index: Int) = "${prefix}Walk${index}Target"

    /**
     * The class's movement step and what it keeps, with [visibility]: `private` for a type of its own, `protected` for a
     * family's base class, and where the Actor started, if [keepsStart], adding what they use to [imports].
     */
    fun StringBuilder.appendMembers(visibility: String, keepsStart: Boolean, imports: MutableSet<String>) {
        imports += BlockCodeGenerator.SCENE_OFFSET_IMPORT
        if (keepsStart) {
            appendLine()
            appendLine("    /**")
            appendLine("     * Where the Actor was when it was added to the Scene.")
            appendLine("     */")
            appendLine("    $visibility var $START_FIELD = SceneOffset.Zero")
        }
        appendLine()
        appendLine("    /**")
        appendLine("     * Whether a Block moved the Actor towards a place on this frame, and whether one is moving it.")
        appendLine("     */")
        appendLine("    private var $HAS_WALKED_FIELD = false")
        appendLine("    private var $IS_WALKING_FIELD = false")
        appendLine()
        appendLine("    /**")
        appendLine("     * Moves the Actor towards [x] and [y] at [speed] on this frame, landing there rather than passing it, and stops it")
        appendLine("     * once it is there: whether it is.")
        appendLine("     */")
        appendLine("    $visibility fun $WALK_FUNCTION(x: Float, y: Float, speed: Float, deltaTimeInMilliseconds: Int): Boolean {")
        appendLine("        $HAS_WALKED_FIELD = true")
        appendLine("        $IS_WALKING_FIELD = !$NAME.isThere(body.position, x, y)")
        appendLine("        velocity = if ($IS_WALKING_FIELD) $NAME.velocityTowards(body.position, x, y, speed, deltaTimeInMilliseconds) else SceneOffset.Zero")
        appendLine("        return !$IS_WALKING_FIELD")
        appendLine("    }")
    }

    /**
     * The object's file, in the generated package of [packageName].
     */
    fun generate(packageName: String) = GeneratedFile.fromResource(NAME, packageName)
}
