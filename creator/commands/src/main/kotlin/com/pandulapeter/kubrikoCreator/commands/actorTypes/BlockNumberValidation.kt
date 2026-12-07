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

import com.pandulapeter.kubrikoCreator.actors.AnimatedValue
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.CameraBlock
import com.pandulapeter.kubrikoCreator.actors.ConditionBlock
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.NumberLimits
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import com.pandulapeter.kubrikoCreator.actors.areEdgesAlong
import com.pandulapeter.kubrikoCreator.actors.isFinite
import com.pandulapeter.kubrikoCreator.actors.leaves
import com.pandulapeter.kubrikoCreator.actors.numberValues
import com.pandulapeter.kubrikoCreator.actors.placeValues

/**
 * Whether every number [this] Block takes is finite and, where a field allows only some, within them. A Property's value
 * or an edge can't be checked before the game runs, so the generated code keeps it within them instead.
 */
internal val BlockDefinition.areNumbersValid
    get() = numberValues.all { it.isFinite && (it as? NumberValue.ActorsWithin)?.distance?.let(NumberLimits.NON_NEGATIVE::contains) != false } && when (this) {
        is ConditionBlock -> condition.leaves.all { leaf ->
            when (leaf) {
                is ConditionDefinition.Chance -> leaf.percent in NumberLimits.PERCENT
                is ConditionDefinition.CanSee -> leaf.distance in NumberLimits.NON_NEGATIVE && leaf.angle in NumberLimits.NON_NEGATIVE
                else -> true
            }
        } &&
            (this as? BlockDefinition.If)?.checkedEvery?.let(NumberLimits.NON_NEGATIVE::contains) != false
        is BlockDefinition.Repeat -> times in NumberLimits.NON_NEGATIVE && times.isWholeWhenFixed
        is BlockDefinition.StartTimer -> seconds in NumberLimits.NON_NEGATIVE
        is TimeBlock.Wait -> seconds in NumberLimits.NON_NEGATIVE
        is MovingBlock.KeepingDistance -> speed in NumberLimits.NON_NEGATIVE && distance in NumberLimits.NON_NEGATIVE
        is MovingBlock.Wander -> listOf(distance, speed, pauseSeconds).all { it in NumberLimits.NON_NEGATIVE }
        is MovingBlock -> speed in NumberLimits.NON_NEGATIVE
        is BlockDefinition.SwitchState -> minimumSeconds?.let(NumberLimits.NON_NEGATIVE::contains) != false
        is BlockDefinition.Animate -> seconds in NumberLimits.NON_NEGATIVE
        is BlockDefinition.SetFrame -> frame in NumberLimits.NON_NEGATIVE && frame.isWholeWhenFixed
        else -> true
    }

/**
 * Whether [this] is drawn anew each time it is read, as a list's item at a random position is too.
 */
internal val NumberValue.isRandom: Boolean get() = this is NumberValue.Random || (this is NumberValue.Item && position.isRandom)

internal val BlockDefinition.areEdgesAlongTheirAxes
    get() = when (this) {
        is BlockDefinition.SetVelocity -> areEdgesAlong(x, y)
        is BlockDefinition.AddToVelocity -> areEdgesAlong(x, y)
        is BlockDefinition.JumpTo -> areEdgesAlong(x, y)
        is BlockDefinition.AddActor -> areEdgesAlong(x, y) && numberValues.none { it.isBetweenAcross }
        is CameraBlock.MoveCamera -> areEdgesAlong(x, y)
        is BlockDefinition.Animate -> (value as? AnimatedValue.Position)?.let { areEdgesAlong(it.x, it.y) } ?: true
        is MovingBlock -> arePointsAlongTheirAxes
        else -> numberValues.none { it.isBetweenAcross } && arePointsAlongTheirAxes
    }

/**
 * Whether each place of [this] Block that is a point, a call's too, takes only the edges along its axes.
 */
private val BlockDefinition.arePointsAlongTheirAxes get() = placeValues.all { (it as? PlaceValue.Point)?.let { point -> areEdgesAlong(point.x, point.y) } ?: true }

/**
 * Whether [this] is between two edges that don't face each other.
 */
private val NumberValue.isBetweenAcross get() = this is NumberValue.BetweenEdges && from.axis != to.axis

/**
 * The numbers of [this] Block that are a direction, a speed, an opacity, a volume, a size, a scale, a time, a shake's
 * strength, a zoom, or what a count or a distance is compared with, which an edge, a position, means nothing as.
 */
internal val BlockDefinition.edgelessNumberValues
    get() = when (this) {
        is BlockDefinition.MoveInDirection -> listOf(direction, speed)
        is BlockDefinition.MoveTowardsNearest -> listOf(speed)
        is BlockDefinition.MoveTowardsOther -> listOf(speed)
        is BlockDefinition.MoveWithKeys -> listOf(speed)
        is BlockDefinition.SetOpacity -> listOf(percent)
        is BlockDefinition.PlaySound -> listOf(volume)
        is BlockDefinition.PlayMusic -> listOf(volume)
        is BlockDefinition.ChangeOpacity -> listOf(by)
        is BlockDefinition.SetSize -> listOf(width, height)
        is BlockDefinition.SetScale -> listOf(scale)
        is BlockDefinition.ChangeScale -> listOf(by)
        is CameraBlock.ShakeCamera -> listOf(strength, durationInMilliseconds)
        is CameraBlock.ZoomCamera -> listOf(zoom)
        is BlockDefinition.Animate -> if (value is AnimatedValue.Position) listOf(seconds) else value.numberValues + seconds
        is BlockDefinition.SwitchState -> listOfNotNull(minimumSeconds)
        is TimeBlock.Wait -> listOf(seconds)
        is MovingBlock.KeepingDistance -> listOf(distance, speed)
        is MovingBlock.Wander -> listOf(distance, speed, pauseSeconds)
        is MovingBlock -> listOf(speed)
        is ConditionBlock -> condition.leaves.mapNotNull { (it as? ConditionDefinition.ActorCount)?.value ?: (it as? ConditionDefinition.Distance)?.value ?: (it as? ConditionDefinition.ListCount)?.value } +
            condition.leaves.filterIsInstance<ConditionDefinition.CanSee>().flatMap { listOf(it.distance, it.angle, it.facing) } +
            listOfNotNull((this as? BlockDefinition.If)?.checkedEvery)
        else -> emptyList()
    }

private val NumberValue.isWholeWhenFixed get() = this !is NumberValue.Fixed || value == value.toLong().toFloat()
