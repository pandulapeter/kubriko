/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

import kotlin.math.roundToInt

/**
 * [this] Block with each fixed number of a field that takes only some numbers (and the conditions it checks, however
 * deep) moved to the closest one it takes, and a whole number field's rounded, as the commands validate them: what a
 * delete leaves a value that read something gone, so the Block is still one the user could have made.
 */
public fun BlockDefinition.withFixedNumbersWithinLimits(): BlockDefinition = when (this) {
    is BlockDefinition.SetOpacity -> copy(percent = percent.within(NumberLimits.PERCENT))
    is BlockDefinition.SetSize -> copy(width = width.within(NumberLimits.NON_NEGATIVE), height = height.within(NumberLimits.NON_NEGATIVE))
    is BlockDefinition.SetScale -> copy(scale = scale.within(NumberLimits.NON_NEGATIVE))
    is BlockDefinition.PlaySound -> copy(volume = volume.within(NumberLimits.VOLUME))
    is BlockDefinition.PlayMusic -> copy(volume = volume.within(NumberLimits.VOLUME))
    is CameraBlock.ZoomCamera -> copy(zoom = zoom.within(NumberLimits.ZOOM))
    is CameraBlock.ShakeCamera -> copy(strength = strength.within(NumberLimits.NON_NEGATIVE), durationInMilliseconds = durationInMilliseconds.within(NumberLimits.NON_NEGATIVE))
    is BlockDefinition.Repeat -> copy(times = times.within(NumberLimits.NON_NEGATIVE, isWhole = true))
    is BlockDefinition.SetFrame -> copy(frame = frame.within(NumberLimits.NON_NEGATIVE, isWhole = true))
    is BlockDefinition.StartTimer -> copy(seconds = seconds.within(NumberLimits.NON_NEGATIVE))
    is BlockDefinition.Animate -> copy(
        seconds = seconds.within(NumberLimits.NON_NEGATIVE),
        value = when (value) {
            is AnimatedValue.Opacity -> value.copy(from = value.from.within(NumberLimits.PERCENT), to = value.to.within(NumberLimits.PERCENT))
            is AnimatedValue.Scale -> value.copy(from = value.from.within(NumberLimits.NON_NEGATIVE), to = value.to.within(NumberLimits.NON_NEGATIVE))
            is AnimatedValue.Position, is AnimatedValue.Color -> value
        },
    )
    is BlockDefinition.If -> copy(condition = condition.withConditionNumbersWithinLimits(), checkedEvery = checkedEvery?.within(NumberLimits.NON_NEGATIVE))
    is BlockDefinition.SwitchState -> copy(minimumSeconds = minimumSeconds?.within(NumberLimits.NON_NEGATIVE))
    is TimeBlock.Wait -> copy(seconds = seconds.within(NumberLimits.NON_NEGATIVE))
    is MovingBlock.WalkTo -> copy(speed = speed.within(NumberLimits.NON_NEGATIVE))
    is MovingBlock.TurnTowards -> copy(speed = speed.within(NumberLimits.NON_NEGATIVE))
    is MovingBlock.Patrol -> copy(speed = speed.within(NumberLimits.NON_NEGATIVE))
    is MovingBlock.SlowToStop -> copy(speed = speed.within(NumberLimits.NON_NEGATIVE))
    is MovingBlock.Follow -> copy(distance = distance.within(NumberLimits.NON_NEGATIVE), speed = speed.within(NumberLimits.NON_NEGATIVE))
    is MovingBlock.KeepAway -> copy(distance = distance.within(NumberLimits.NON_NEGATIVE), speed = speed.within(NumberLimits.NON_NEGATIVE))
    is MovingBlock.Wander -> copy(
        distance = distance.within(NumberLimits.NON_NEGATIVE),
        speed = speed.within(NumberLimits.NON_NEGATIVE),
        pauseSeconds = pauseSeconds.within(NumberLimits.NON_NEGATIVE),
    )
    is TimeBlock.WaitUntil -> copy(condition = condition.withConditionNumbersWithinLimits())
    else -> this
}

private fun ConditionDefinition.withConditionNumbersWithinLimits(): ConditionDefinition = when (this) {
    is ConditionDefinition.Chance -> copy(percent = percent.within(NumberLimits.PERCENT))
    is ConditionDefinition.CanSee -> copy(distance = distance.within(NumberLimits.NON_NEGATIVE), angle = angle.within(NumberLimits.NON_NEGATIVE))
    is ConditionDefinition.Combined -> copy(conditions = conditions.map { it.withConditionNumbersWithinLimits() })
    else -> this
}

private fun NumberValue.within(limits: NumberLimits, isWhole: Boolean = false) =
    if (this is NumberValue.Fixed) NumberValue.Fixed(limits.clamp(if (isWhole && value.isFinite()) value.roundToInt().toFloat() else value)) else this
