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
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.GeneratedNames
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.REMOVED_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.stringLiteral
import com.pandulapeter.kubrikoCreator.actors.values

/**
 * The Blocks that move the Actor in relation to a place ([MovingBlock]) in a routine, through the movement steps of its
 * class ([BlockNeed.WALKING], [BlockNeed.KEEPING_DISTANCE], [BlockNeed.TURNING]) and `GeneratedMovement` (`codegen/GeneratedMovement.kt` among the
 * resources, which Creator's own tests compile and run): a step sets the velocity for the frame, landing on the place, or at
 * the distance from it, rather than passing it. Walking clears it once the Actor is there, and keeping a distance leaves it
 * alone while the Actor is at it. The update clears it on a frame no moving Block moved the Actor on, so an Actor whose
 * routine ended mid-way never drifts on, unless something else set the velocity since, which then holds.
 *
 * A point is worked out as the Block starts, so a random one doesn't change while the Actor goes there, and an Actor is
 * found then and followed as it moves, each kept in fields of the routine ([fieldsOf]); one that is removed, or that isn't
 * there, ends the Block at once.
 */
internal object MovingCode {
    const val WALK_FUNCTION = "_walkTowards"
    private const val KEEP_DISTANCE_FUNCTION = "_keepDistance"
    private const val TURN_FUNCTION = "_turnTowards"
    private const val HAS_WALKED_FIELD = "_hasWalked"
    private const val IS_WALKING_FIELD = "_isWalking"
    const val START_FIELD = "_start"
    private const val LOST_ACTOR_FIELD = "_hasLostActor"
    private const val TARGET = "_target"
    private const val FULL_TURN = "6.2831855f"
    private const val INDENT = BlockCodeGenerator.INDENT

    /**
     * How many points a wander chooses among at most to find one the Actor fits at.
     */
    private const val WANDER_TRIES = 8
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
     * The velocity's setter: whatever sets it takes it over from the moving Block that moved the Actor, so that it stays
     * once none does, even where it is the very velocity the Block set.
     */
    val VELOCITY_SETTER_LINES = listOf(
        "        set(value) {",
        "            field = value",
        "            $IS_WALKING_FIELD = false",
        "        }",
    )

    /**
     * The fields the routine keeps [block], at [index] of its Blocks, in between frames: the point it goes to, or the Actor
     * it follows, and for a wander, the point it walks to (NaN until one is chosen) and how long it still pauses there.
     */
    fun fieldsOf(block: MovingBlock, prefix: String, index: Int, scope: BlockScope): List<String> = when (block) {
        is MovingBlock.Patrol -> PatrolCode.fieldsOf(block, prefix, index, scope)
        is MovingBlock.SlowToStop -> emptyList()
        is MovingBlock.ToPlace -> placeFieldsOf(block.place, prefix, "$index", scope) + wanderFieldsOf(block, prefix, index)
    }

    /**
     * The fields keeping [place], under [key]: the point, or the Actor followed, if there is one to follow.
     */
    fun placeFieldsOf(place: PlaceValue, prefix: String, key: String, scope: BlockScope): List<String> = when (place) {
        is PlaceValue.Point, PlaceValue.Start -> listOf("private var ${xField(prefix, key)} = 0f", "private var ${yField(prefix, key)} = 0f")
        PlaceValue.Other, is PlaceValue.Nearest, is PlaceValue.Marker -> listOfNotNull(targetClassOf(place, scope)?.let { "private var ${targetField(prefix, key)}: $it? = null" })
    }

    private fun wanderFieldsOf(block: MovingBlock, prefix: String, index: Int) = if (block is MovingBlock.Wander) {
        listOf("private var ${toXField(prefix, "$index")} = Float.NaN", "private var ${toYField(prefix, "$index")} = Float.NaN", "private var ${pauseField(prefix, "$index")} = 0")
    } else {
        emptyList()
    }

    /**
     * The comment [block] is where it has nowhere to go, so it takes no time: outside an Actor type, where there is no
     * other Actor, and for a type that doesn't exist or isn't chosen. Null where it has somewhere.
     */
    fun nowhereCommentOf(block: MovingBlock, scope: BlockScope): String? = when (block) {
        is MovingBlock.Patrol -> PatrolCode.nowhereCommentOf(block)
        is MovingBlock.SlowToStop -> null
        is MovingBlock.ToPlace -> nowhereCommentOf(block.place, scope)
    }

    private fun nowhereCommentOf(place: PlaceValue, scope: BlockScope): String? = when (place) {
        is PlaceValue.Point, PlaceValue.Start -> null
        PlaceValue.Other, is PlaceValue.Nearest, is PlaceValue.Marker -> when {
            targetClassOf(place, scope) != null -> null
            place is PlaceValue.Nearest -> "// Choose an Actor type for this Block."
            place is PlaceValue.Marker -> "// Name a Marker for this Block."
            else -> "// There is no other Actor here, so this Block has nowhere to go."
        }
    }

    /**
     * The lines starting [block], at [index] of the routine's Blocks, before its first frame of moving: where it goes. It
     * has somewhere to go ([nowhereCommentOf]).
     */
    fun startOf(block: MovingBlock, prefix: String, index: Int, scope: BlockScope): BlockCode = when (block) {
        is MovingBlock.Patrol -> PatrolCode.startOf(block, prefix, index, scope)
        is MovingBlock.SlowToStop -> BlockCode.NONE
        is MovingBlock.ToPlace -> placeStartOf(block.place, prefix, "$index", scope).let { start ->
            if (block is MovingBlock.Wander) start.copy(lines = start.lines + "${toXField(prefix, "$index")} = Float.NaN" + "${pauseField(prefix, "$index")} = 0") else start
        }
    }

    /**
     * The lines working [place] out under [key] as the Actor sets off for it: none where it is nowhere ([nowhereCommentOf]).
     */
    fun placeStartOf(place: PlaceValue, prefix: String, key: String, scope: BlockScope): BlockCode = if (nowhereCommentOf(place, scope) != null) BlockCode.NONE else when (place) {
        is PlaceValue.Point -> BlockCode(
            lines = listOf("${xField(prefix, key)} = ${NumberValueCode.float(place.x, scope)}", "${yField(prefix, key)} = ${NumberValueCode.float(place.y, scope)}"),
        )
        PlaceValue.Start -> BlockCode(
            lines = listOf("${xField(prefix, key)} = $START_FIELD.x.raw", "${yField(prefix, key)} = $START_FIELD.y.raw"),
            needs = setOf(BlockNeed.START_PLACE),
        )
        PlaceValue.Other -> BlockCode(listOf("${targetField(prefix, key)} = ${OtherActorCode.OTHER}"))
        is PlaceValue.Nearest -> BlockCode(
            lines = listOf("${targetField(prefix, key)} = ${ActorTypeValueCode.nearestCall(stringLiteral(place.actorType), "this")} as? ${checkNotNull(targetClassOf(place, scope))}"),
            needs = ActorTypeValueCode.needs,
        )
        is PlaceValue.Marker -> BlockCode(
            lines = listOf("${targetField(prefix, key)} = ${SceneMarkerCode.nearestCall(TextAndToggleValueCode.text(place.name, scope), "body.position.x.raw", "body.position.y.raw")}"),
            needs = SceneMarkerCode.needs,
        )
    }

    /**
     * Whether [block], which has somewhere to go ([nowhereCommentOf]), may end, so the Blocks after it run: one walking to
     * a place ends there, one turning once it faces it, one slowing down once it stands still, one keeping a distance or wandering only once the Actor its place
     * is gets removed, and a patrol never.
     */
    fun endsOf(block: MovingBlock): Boolean = when (block) {
        is MovingBlock.WalkTo, is MovingBlock.TurnTowards, is MovingBlock.SlowToStop -> true
        is MovingBlock.Patrol -> false
        is MovingBlock.KeepingDistance, is MovingBlock.Wander -> block.place.let { it == PlaceValue.Other || it is PlaceValue.Nearest || it is PlaceValue.Marker }
    }

    /**
     * The lines of [block], which has somewhere to go ([nowhereCommentOf]), moving the Actor on each frame and returning
     * until the next while it goes on, then letting go of the Actor it followed, where it ends ([endsOf]). Its numbers are
     * worked out on each frame.
     */
    fun waitingOf(block: MovingBlock, prefix: String, index: Int, scope: BlockScope, deltaTime: String): BlockCode = when (block) {
        is MovingBlock.WalkTo -> arrivingOf(block, WALK_FUNCTION, setOf(BlockNeed.WALKING, BlockNeed.MOVEMENT), prefix, index, scope, deltaTime)
        is MovingBlock.TurnTowards -> arrivingOf(block, TURN_FUNCTION, setOf(BlockNeed.TURNING), prefix, index, scope, deltaTime)
        is MovingBlock.KeepingDistance -> keepingDistanceOf(block, prefix, index, scope, deltaTime)
        is MovingBlock.Wander -> wanderingOf(block, prefix, index, scope, deltaTime)
        is MovingBlock.Patrol -> PatrolCode.waitingOf(block, prefix, index, scope, deltaTime)
        is MovingBlock.SlowToStop -> BlockCode(
            lines = listOf(
                "velocity = $NAME.slowedDown(velocity, ${NumberValueCode.float(block.speed, scope)}, $deltaTime)",
                "if (!$NAME.isStill(velocity)) return",
            ),
            needs = NumberValueCode.needsOf(block.values.numbers, scope) + BlockNeed.MOVEMENT,
        )
    }

    /**
     * Pauses while the pause lasts, then chooses a point around the place unless one is chosen, and walks there, pausing
     * once it is there: on the frame a pause ends, it walks on at once.
     */
    private fun wanderingOf(block: MovingBlock.Wander, prefix: String, index: Int, scope: BlockScope, deltaTime: String): BlockCode {
        val toX = toXField(prefix, "$index")
        val toY = toYField(prefix, "$index")
        val pause = pauseField(prefix, "$index")
        fun choosing(x: String, y: String) = listOf(
            "val _reach = $NAME.reachWithin(${NumberValueCode.float(block.distance, scope)}, ${NumberValueCode.RANDOM}.nextFloat())",
            "val _angle = ${NumberValueCode.RANDOM}.nextFloat() * $FULL_TURN",
            "$toX = $x + kotlin.math.cos(_angle) * _reach",
            "$toY = $y + kotlin.math.sin(_angle) * _reach",
        ).let { lines ->
            // One where nothing solid is, unless none of a few is.
            if (scope.goesAround) listOf("var _tries = 0", "do {") + lines.map { INDENT + it } + "} while (++_tries < $WANDER_TRIES && !${NavigationCode.fitsAt(toX, toY)})" else lines
        }
        fun lines(x: String, y: String) = listOf(
            "if ($pause > 0) {",
            "$INDENT$pause -= $deltaTime",
            "${INDENT}if ($pause > 0) return",
            "}",
            "if ($toX.isNaN()) {",
        ) + choosing(x, y).map { INDENT + it } + listOf(
            "}",
            "if ($WALK_FUNCTION($toX, $toY, ${NumberValueCode.float(block.speed, scope)}, $deltaTime)) {",
            "$INDENT$toX = Float.NaN",
            "$INDENT$pause = ${NumberValueCode.milliseconds(block.pauseSeconds, scope)}",
            "}",
            "return",
        )
        val needs = NumberValueCode.needsOf(block.values.numbers, scope) + BlockNeed.WALKING + BlockNeed.MOVEMENT
        return when (block.place) {
            is PlaceValue.Point, PlaceValue.Start -> BlockCode(lines(xField(prefix, "$index"), yField(prefix, "$index")), needs)
            PlaceValue.Other, is PlaceValue.Nearest, is PlaceValue.Marker -> {
                val field = targetField(prefix, "$index")
                BlockCode(
                    lines = listOf("$field?.takeUnless { $TARGET -> $TARGET.$REMOVED_FIELD }?.let { $TARGET ->") +
                        lines("$TARGET.body.position.x.raw", "$TARGET.body.position.y.raw").map { INDENT + it } +
                        "}" + "$LOST_ACTOR_FIELD = true" + "$field = null",
                    needs = needs + BlockNeed.LOST_ACTOR,
                )
            }
        }
    }

    private fun keepingDistanceOf(block: MovingBlock.KeepingDistance, prefix: String, index: Int, scope: BlockScope, deltaTime: String): BlockCode {
        val arguments = "${NumberValueCode.float(block.distance, scope)}, ${NumberValueCode.float(block.speed, scope)}, $deltaTime, ${block is MovingBlock.KeepAway}"
        val needs = NumberValueCode.needsOf(block.values.numbers, scope) + BlockNeed.KEEPING_DISTANCE + BlockNeed.MOVEMENT
        return when (block.place) {
            is PlaceValue.Point, PlaceValue.Start -> BlockCode(
                lines = listOf("$KEEP_DISTANCE_FUNCTION(${xField(prefix, "$index")}, ${yField(prefix, "$index")}, $arguments)", "return"),
                needs = needs,
            )
            PlaceValue.Other, is PlaceValue.Nearest, is PlaceValue.Marker -> {
                val field = targetField(prefix, "$index")
                BlockCode(
                    lines = listOf(
                        "$field?.takeUnless { $TARGET -> $TARGET.$REMOVED_FIELD }?.let { $TARGET ->",
                        "$INDENT$KEEP_DISTANCE_FUNCTION($TARGET.body.position.x.raw, $TARGET.body.position.y.raw, $arguments)",
                        "${INDENT}return",
                        "}",
                        "$LOST_ACTOR_FIELD = true",
                        "$field = null",
                    ),
                    needs = needs + BlockNeed.LOST_ACTOR,
                )
            }
        }
    }

    /**
     * The lines of [block], which ends once [function] says the Actor got where it goes.
     */
    private fun arrivingOf(block: MovingBlock.ToPlace, function: String, functionNeeds: Set<BlockNeed>, prefix: String, index: Int, scope: BlockScope, deltaTime: String): BlockCode {
        val arrival = arrivalOf(block.place, function, prefix, "$index", NumberValueCode.float(block.speed, scope), deltaTime)
        val needs = NumberValueCode.needsOf(block.values.numbers, scope) + functionNeeds
        val target = targetField(prefix, "$index")
        return when (block.place) {
            is PlaceValue.Point, PlaceValue.Start -> BlockCode(listOf("if (!$arrival) return"), needs)
            PlaceValue.Other, is PlaceValue.Nearest, is PlaceValue.Marker -> BlockCode(
                lines = listOf("if (!$arrival) return", "$LOST_ACTOR_FIELD = $target.let { $TARGET -> $TARGET == null || $TARGET.$REMOVED_FIELD }", "$target = null"),
                needs = needs + BlockNeed.LOST_ACTOR,
            )
        }
    }

    /**
     * What lets go of the Actor [place], kept under [key], names once the Block reached it or it was gone, so a removed one
     * isn't held on to.
     */
    fun placeEndOf(place: PlaceValue, prefix: String, key: String): List<String> = when (place) {
        is PlaceValue.Point, PlaceValue.Start -> emptyList()
        PlaceValue.Other, is PlaceValue.Nearest, is PlaceValue.Marker -> listOf("${targetField(prefix, key)} = null")
    }

    /**
     * Whether the Actor got to [place], kept under [key], once [function] moved it there at [speed] on this frame: at once for
     * an Actor that is removed, or that isn't there.
     */
    fun arrivalOf(place: PlaceValue, function: String, prefix: String, key: String, speed: String, deltaTime: String): String = when (place) {
        is PlaceValue.Point, PlaceValue.Start -> "$function(${xField(prefix, key)}, ${yField(prefix, key)}, $speed, $deltaTime)"
        PlaceValue.Other, is PlaceValue.Nearest, is PlaceValue.Marker ->
            "${targetField(prefix, key)}.let { $TARGET -> $TARGET == null || $TARGET.$REMOVED_FIELD || $function($TARGET.body.position.x.raw, $TARGET.body.position.y.raw, $speed, $deltaTime) }"
    }

    /**
     * The class the Actor [place] names is of, as the field following it holds it, or null where there is none to follow:
     * outside an Actor type, for the other Actor where there is none, and for a type that doesn't exist or isn't chosen,
     * whose Actors could never be told removed.
     */
    fun targetClassOf(place: PlaceValue, scope: BlockScope): String? = when {
        scope.kind != BlockTypeKind.ACTOR -> null
        place == PlaceValue.Other -> scope.otherActor?.actorType
        place is PlaceValue.Nearest -> place.actorType
        else -> null
    }?.takeIf { it in scope.actorTypeNames }?.let(scope::classOf) ?: SceneMarkerCode.NAME.takeIf {
        scope.kind == BlockTypeKind.ACTOR && place is PlaceValue.Marker && place.name != TextValue.Fixed("")
    }

    /**
     * The condition checking whether the last moving Block going after an Actor ended because the Actor was gone.
     */
    fun lostActorConditionOf(condition: ConditionDefinition.LostActor): BlockCode =
        BlockCode(listOf((if (condition.isLost) "" else "!") + LOST_ACTOR_FIELD), needs = setOf(BlockNeed.LOST_ACTOR))

    private fun xField(prefix: String, key: String) = "${prefix}Walk${key}X"

    private fun yField(prefix: String, key: String) = "${prefix}Walk${key}Y"

    private fun targetField(prefix: String, key: String) = "${prefix}Walk${key}Target"

    private fun toXField(prefix: String, key: String) = "${prefix}Walk${key}ToX"

    private fun toYField(prefix: String, key: String) = "${prefix}Walk${key}ToY"

    private fun pauseField(prefix: String, key: String) = "${prefix}Walk${key}Pause"

    /**
     * The class's movement steps and what they keep, as far as [features] need them, with [visibility]: `private` for a type of
     * its own, `protected` for a family's base class, adding what they use to [imports].
     */
    fun StringBuilder.appendMembers(visibility: String, features: ActorTypeFeatures, imports: MutableSet<String>) {
        val walks = features.walks
        val keepsDistance = features.keepsDistance
        val keepsStart = features.keepsStart
        if (walks || keepsDistance || keepsStart) imports += BlockCodeGenerator.SCENE_OFFSET_IMPORT
        if (keepsStart) {
            appendLine()
            appendLine("    /**")
            appendLine("     * Where the Actor was when it was added to the Scene.")
            appendLine("     */")
            appendLine("    $visibility var $START_FIELD = SceneOffset.Zero")
        }
        if (walks || keepsDistance) {
            appendLine()
            appendLine("    /**")
            appendLine("     * Whether a moving Block moved the Actor on this frame, and whether the velocity is the one such a Block set.")
            appendLine("     */")
            appendLine("    private var $HAS_WALKED_FIELD = false")
            appendLine("    private var $IS_WALKING_FIELD = false")
        }
        if (features.tracksLostActor) {
            appendLine()
            appendLine("    /**")
            appendLine("     * Whether the last moving Block going after an Actor ended because the Actor was gone.")
            appendLine("     */")
            appendLine("    $visibility var $LOST_ACTOR_FIELD = false")
        }
        if (walks) appendWalkFunction(visibility, features.goesAround)
        if (keepsDistance) appendKeepDistanceFunction(visibility, features.goesAround)
        if (features.turns) appendTurnFunction(visibility)
    }

    private fun StringBuilder.appendTurnFunction(visibility: String) {
        appendLine()
        appendLine("    /**")
        appendLine("     * Turns the Actor towards [x] and [y] at [speed] degrees per second on this frame, the shorter way round, landing on")
        appendLine("     * the direction rather than passing it: whether it faces it.")
        appendLine("     */")
        appendLine("    $visibility fun $TURN_FUNCTION(x: Float, y: Float, speed: Float, deltaTimeInMilliseconds: Int): Boolean {")
        appendLine("        body.rotation = $NAME.rotationTowards(body.rotation, body.position, x, y, speed, deltaTimeInMilliseconds)")
        appendLine("        return $NAME.isFacing(body.rotation, body.position, x, y)")
        appendLine("    }")
    }

    private fun StringBuilder.appendWalkFunction(visibility: String, goesAround: Boolean) {
        appendLine()
        appendLine("    /**")
        appendLine("     * Moves the Actor towards [x] and [y] at [speed] on this frame, landing there rather than passing it, and stops it")
        appendLine("     * once it is there${if (goesAround) ", or as near as solid Actors let it get" else ""}: whether it is.")
        appendLine("     */")
        appendLine("    $visibility fun $WALK_FUNCTION(x: Float, y: Float, speed: Float, deltaTimeInMilliseconds: Int): Boolean {")
        appendLine("        $HAS_WALKED_FIELD = true")
        if (goesAround) {
            appendLine("        val next = ${NavigationCode.nextOf("x", "y")}")
            appendLine("        val isThere = $NAME.isThere(body.position, x, y) || ${NavigationCode.IS_AT_END}")
        } else {
            appendLine("        val isThere = $NAME.isThere(body.position, x, y)")
        }
        val (towardsX, towardsY) = if (goesAround) "next.x.raw" to "next.y.raw" else "x" to "y"
        appendLine("        velocity = if (isThere) SceneOffset.Zero else $NAME.velocityTowards(body.position, $towardsX, $towardsY, speed, deltaTimeInMilliseconds)")
        appendLine("        $IS_WALKING_FIELD = !isThere")
        appendLine("        return isThere")
        appendLine("    }")
    }

    private fun StringBuilder.appendKeepDistanceFunction(visibility: String, goesAround: Boolean) {
        appendLine()
        appendLine("    /**")
        appendLine("     * Moves the Actor to [distance] from [x] and [y] at [speed] on this frame, towards the place while it is farther, or")
        appendLine("     * away from it while it is nearer if [isAway], and leaves its velocity alone while it is there.")
        appendLine("     */")
        appendLine("    $visibility fun $KEEP_DISTANCE_FUNCTION(x: Float, y: Float, distance: Float, speed: Float, deltaTimeInMilliseconds: Int, isAway: Boolean) {")
        appendLine("        ${if (goesAround) "var" else "val"} walkVelocity = $NAME.velocityToDistance(body.position, x, y, distance, speed, deltaTimeInMilliseconds, isAway)")
        appendLine("        if (walkVelocity == SceneOffset.Zero) return")
        if (goesAround) {
            appendLine("        if (!isAway) {")
            appendLine("            val next = ${NavigationCode.nextOf("x", "y")}")
            appendLine("            if (${NavigationCode.IS_AT_END}) return")
            appendLine("            if (next.x.raw != x || next.y.raw != y) walkVelocity = $NAME.velocityTowards(body.position, next.x.raw, next.y.raw, speed, deltaTimeInMilliseconds)")
            appendLine("        }")
        }
        appendLine("        $HAS_WALKED_FIELD = true")
        appendLine("        velocity = walkVelocity")
        appendLine("        $IS_WALKING_FIELD = true")
        appendLine("    }")
    }

    /**
     * The object's file, in the generated package of [packageName].
     */
    fun generate(packageName: String) = GeneratedFile.fromResource(NAME, packageName)
}
