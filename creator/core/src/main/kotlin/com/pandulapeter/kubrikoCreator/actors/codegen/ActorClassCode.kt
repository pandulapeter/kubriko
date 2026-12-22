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

import com.pandulapeter.kubrikoCreator.actors.ActorShape
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.TimerNaming
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.BOUNCE_OFF_FUNCTION
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.DIRECTION_FUNCTION
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.NUMBER_TEXT_FUNCTION
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.REMOVED_FIELD
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.STEERING_FUNCTION
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.stringLiteral
import com.pandulapeter.kubrikoCreator.actors.codegen.ScenesCodeGenerator.SCENE_CHANGES_WHEN_ADDED_FIELD

/**
 * The parts of a generated Actor class that a type of its own ([ActorTypeCodeGenerator]) and the base class of a family
 * ([ActorFamilyCodeGenerator]) share, so that the two behave the same, some of which Manager types
 * ([ManagerTypeCodeGenerator]) share too.
 */
internal object ActorClassCode {

    /**
     * The longest step a frame moves an Actor by, so that a hitch, not a slow frame rate, is what is capped: down to 10
     * frames per second Actors move in step with Timers and animations. Collisions are checked once a frame, so below 30
     * frames per second a fast Actor moves up to three times as far between two checks as at 30, and can pass through a
     * thin one it would hit at 30 and up. `GeneratedMovement.MAXIMUM_STEP_IN_MILLISECONDS` is the same.
     */
    private const val MAXIMUM_MOVEMENT_DELTA_IN_MILLISECONDS = 100

    const val MOVEMENT_LINE = "        body.position += velocity * (deltaTimeInMilliseconds.coerceAtMost($MAXIMUM_MOVEMENT_DELTA_IN_MILLISECONDS) / 1000f)"

    /**
     * Whether Kubriko removed the Actor. A field of its own rather than [REMOVED_FIELD] set in `onRemoved`, which would run
     * the removed Event for a Scene change too, and couldn't be told from a Block's if Kotlin adds the Actor again.
     */
    const val LEFT_FIELD = "_hasLeft"

    /**
     * Skips the rest of a function for an Actor that a Block removed, since removing only happens after the frame.
     */
    const val REMOVED_GUARD = "        if ($REMOVED_FIELD) return"

    /**
     * Whether the Actor was removed: by a Block, set right away, while removing happens after the frame, so until then it
     * neither updates nor collides, and can't be hit, or score, twice, or in any other way, once it left ([LEFT_FIELD]).
     */
    fun StringBuilder.appendRemovedField() {
        appendLine()
        appendLine("    /**")
        appendLine("     * Whether the Actor left the game, however it was removed, and wasn't added again.")
        appendLine("     */")
        appendLine("    private var $LEFT_FIELD = false")
        appendLine()
        appendLine("    /**")
        appendLine("     * Set by the Blocks that remove this Actor, which Kubriko does after the frame: until then, it is skipped. Also")
        appendLine("     * true once it left the game in any other way.")
        appendLine("     */")
        appendLine("    var $REMOVED_FIELD = false")
        appendLine("        get() = field || $LEFT_FIELD")
    }

    /**
     * @param isWalked Whether moving Blocks may set it too, so that any other change takes it over from them ([MovingCode]).
     */
    fun StringBuilder.appendVelocityField(modifiers: String, isWalked: Boolean) {
        appendLine()
        appendLine("    /**")
        appendLine("     * In scene units per second: the Actor moves by this much every second.")
        appendLine("     */")
        appendLine("    ${modifiers}var velocity = SceneOffset.Zero")
        if (isWalked) MovingCode.VELOCITY_SETTER_LINES.forEach(::appendLine)
    }

    fun StringBuilder.appendBodyCenter() {
        appendLine()
        appendLine("    /**")
        appendLine("     * The middle of the Actor in the Scene, wherever its pivot is, which is where its collision mask goes.")
        appendLine("     */")
        appendLine("    private val bodyCenter get() = body.axisAlignedBoundingBox.let { (it.min + it.max) / 2 }")
    }

    /**
     * @param visibility `private` for a type of its own or a Manager type, `protected` for a family's base class.
     */
    fun StringBuilder.appendTimerFields(timers: List<String>, visibility: String) = timers.forEach { timer ->
        appendLine()
        appendLine("    /**")
        appendLine("     * Until $timer finishes, 0 while it doesn't run, or below 0 on the frame it finishes until its Event runs, and how")
        appendLine("     * often it finishes again, or 0 if it doesn't.")
        appendLine("     */")
        appendLine("    $visibility var ${TimerNaming.remainingField(timer)} = 0L")
        appendLine("    $visibility var ${TimerNaming.periodField(timer)} = 0L")
    }

    /**
     * @param source Where the initial values come from: the constructor's parameters of the same names, or the state's.
     */
    fun StringBuilder.appendPropertyFields(properties: List<PropertyDefinition>, source: String = "", overridden: Set<String> = emptySet()) = properties.forEach { property ->
        appendLine()
        // Kubriko's Scene editor has no field for a list, which Creator's own shows.
        if (!PropertyKind.of(property).isList) appendLine("    @set:Exposed(name = ${stringLiteral(property.name)})")
        appendLine("    ${if (property.name in overridden) "override " else ""}var ${property.name}: ${PropertyKind.of(property).kotlinType} = $source${property.name}")
    }

    /**
     * Counts the running ones of [timers] down in `update`, before anything on that frame can start one, which then takes
     * its whole time. One that finishes is left below 0 for [appendTimerFinishes], as far as it overshot and one more, so
     * that stopping it (0) or starting it again in between keeps it from finishing.
     */
    fun StringBuilder.appendTimerCounts(timers: List<String>) = timers.forEach { timer ->
        val remaining = TimerNaming.remainingField(timer)
        appendLine("        if ($remaining > 0) $remaining -= if ($remaining > deltaTimeInMilliseconds) deltaTimeInMilliseconds else deltaTimeInMilliseconds + 1")
    }

    /**
     * Starts each of [timers] that finishes on this frame ([appendTimerCounts]) again if it repeats, then runs its Event
     * ([callOf]), if it has one, with [afterCall] after it. A repeating Timer carries the time it overshot into its next
     * round, and its Event may start or stop it again.
     */
    fun StringBuilder.appendTimerFinishes(timers: List<String>, afterCall: String? = null, callOf: (String) -> String?) = timers.forEach { timer ->
        val remaining = TimerNaming.remainingField(timer)
        val period = TimerNaming.periodField(timer)
        appendLine("        if ($remaining < 0) {")
        appendLine("            $remaining = if ($period > 0) ($remaining + 1 + $period).coerceAtLeast(1) else 0")
        callOf(timer)?.let { call ->
            appendLine("            $call")
            afterCall?.let { appendLine("            $it") }
        }
        appendLine("        }")
    }

    /**
     * The velocity of a speed in a direction, for the Move in a direction Block. A function rather than lines of the
     * Block, so the direction and the speed are each read once, with no local of the Block in scope.
     *
     * @param visibility `private` for a type of its own, `protected` for a family's base class.
     */
    fun StringBuilder.appendDirectionFunction(visibility: String) {
        appendLine()
        appendLine("    /**")
        appendLine("     * The velocity of [speed] towards [directionInDegrees], clockwise from the right (a degree is 0.017453292 radians).")
        appendLine("     */")
        appendLine("    $visibility fun $DIRECTION_FUNCTION(directionInDegrees: Float, speed: Float): SceneOffset {")
        appendLine("        val radians = directionInDegrees * 0.017453292f")
        appendLine("        return SceneOffset((cos(radians) * speed).sceneUnit, (sin(radians) * speed).sceneUnit)")
        appendLine("    }")
    }

    /**
     * The velocity of the Move with keys Block: a function rather than lines of the Block, so the speed is read once,
     * with no local of the Block in scope. Opposite keys cancel out, and a diagonal is as fast as a straight line.
     *
     * @param visibility `private` for a type of its own, `protected` for a family's base class.
     */
    fun StringBuilder.appendSteeringFunction(visibility: String) {
        appendLine()
        appendLine("    /**")
        appendLine("     * The velocity of [speed] towards the keys held: opposite keys cancel out, a diagonal is as fast as a straight")
        appendLine("     * line (0.70710677 is the square root of a half), and without [movesDiagonally] left and right win over up and down.")
        appendLine("     */")
        appendLine("    $visibility fun $STEERING_FUNCTION(speed: Float, isLeftHeld: Boolean, isRightHeld: Boolean, isUpHeld: Boolean, isDownHeld: Boolean, movesDiagonally: Boolean): SceneOffset {")
        appendLine("        val x = (if (isRightHeld) 1f else 0f) - (if (isLeftHeld) 1f else 0f)")
        appendLine("        val y = if (x != 0f && !movesDiagonally) 0f else (if (isDownHeld) 1f else 0f) - (if (isUpHeld) 1f else 0f)")
        appendLine("        val step = if (x != 0f && y != 0f) speed * 0.70710677f else speed")
        appendLine("        return SceneOffset((x * step).sceneUnit, (y * step).sceneUnit)")
        appendLine("    }")
    }

    /**
     * Turns a number into text without its ".0" when it is a whole number, for [NUMBER_TEXT_FUNCTION]; one too large for a
     * `Long` to hold exactly stays as `Float` writes it.
     */
    fun StringBuilder.appendNumberTextFunction(visibility: String) {
        appendLine()
        appendLine("    $visibility fun Float.$NUMBER_TEXT_FUNCTION() = if (this % 1f == 0f && this > -1e15f && this < 1e15f) toLong().toString() else toString()")
    }

    /**
     * Keeps a Dynamic Actor updating while it is far outside the screen, as GameMaker's instances do: a Scene can be
     * larger than the screen, and its Timers, spawners, and chasers have to keep working there.
     */
    fun StringBuilder.appendAlwaysActive() {
        appendLine()
        appendLine("    override val isAlwaysActive = true")
    }

    /**
     * Turns the velocity away from the other Actor, on the axis they overlap less on, for the Bounce off it Block.
     *
     * @param visibility `private` for a type of its own, `protected` for a family's base class.
     */
    fun StringBuilder.appendBounceOffFunction(visibility: String) {
        appendLine()
        appendLine("    /**")
        appendLine("     * Turns the velocity away from [other], on the axis they overlap less on.")
        appendLine("     */")
        appendLine("    $visibility fun $BOUNCE_OFF_FUNCTION(other: Visible) {")
        appendLine("        val offset = body.position - other.body.position")
        appendLine("        if (offset.x.raw.absoluteValue * (body.size.height + other.body.size.height).raw >= offset.y.raw.absoluteValue * (body.size.width + other.body.size.width).raw) {")
        appendLine("            velocity = SceneOffset(if (offset.x > SceneUnit.Zero) velocity.x.raw.absoluteValue.sceneUnit else -velocity.x.raw.absoluteValue.sceneUnit, velocity.y)")
        appendLine("        } else {")
        appendLine("            velocity = SceneOffset(velocity.x, if (offset.y > SceneUnit.Zero) velocity.y.raw.absoluteValue.sceneUnit else -velocity.y.raw.absoluteValue.sceneUnit)")
        appendLine("        }")
        appendLine("    }")
    }

    /**
     * Orders collision targets so that a descendant comes before its ancestors: `is MonsterBase` would catch a `Zombie`
     * too, so the more specific Event has to be asked first.
     */
    fun collisionTargetOrder(family: ActorTypeFamily) = compareByDescending<String> { family.ancestorsOf(it).size }.thenBy { it }

    /**
     * The field of how many times the Scene had changed when the Actor was added, which the camera reads too where the
     * Actor [usesCamera], and which a family's children read as they queue custom Events, so it has [visibility].
     */
    fun StringBuilder.appendSceneChangesField(usesCamera: Boolean, visibility: String) {
        appendLine()
        appendLine("    /**")
        appendLine("     * How many times the Scene had changed when the Actor was added, which tells whether it belongs to the Scene shown.")
        appendLine("     */")
        if (usesCamera) {
            appendLine("    @kotlin.concurrent.Volatile")
            appendLine("    final override var $SCENE_CHANGES_WHEN_ADDED_FIELD = 0")
            appendLine("        private set")
        } else {
            appendLine("    $visibility var $SCENE_CHANGES_WHEN_ADDED_FIELD = 0")
        }
    }
}
