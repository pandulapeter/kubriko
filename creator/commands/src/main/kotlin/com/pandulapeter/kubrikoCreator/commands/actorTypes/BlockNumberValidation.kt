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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.AnimatedValue
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.BlockTypeNaming
import com.pandulapeter.kubrikoCreator.actors.CameraBlock
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionKind
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.FontFiles
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.ListBlock
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberLimits
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.PropertyNaming
import com.pandulapeter.kubrikoCreator.actors.PropertyReference
import com.pandulapeter.kubrikoCreator.actors.ResourceKind
import com.pandulapeter.kubrikoCreator.actors.ScreenTextDefinition
import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import com.pandulapeter.kubrikoCreator.actors.TimerNaming
import com.pandulapeter.kubrikoCreator.actors.actorTypeReferences
import com.pandulapeter.kubrikoCreator.actors.areEdgesAlong
import com.pandulapeter.kubrikoCreator.actors.customBlockCalls
import com.pandulapeter.kubrikoCreator.actors.fixedArgb
import com.pandulapeter.kubrikoCreator.actors.fixedMusicPaths
import com.pandulapeter.kubrikoCreator.actors.fixedPath
import com.pandulapeter.kubrikoCreator.actors.fixedSoundPaths
import com.pandulapeter.kubrikoCreator.actors.isFinite
import com.pandulapeter.kubrikoCreator.actors.leaves
import com.pandulapeter.kubrikoCreator.actors.numberValues
import com.pandulapeter.kubrikoCreator.actors.propertyReference
import com.pandulapeter.kubrikoCreator.actors.propertyReferences
import com.pandulapeter.kubrikoCreator.actors.readsEdges
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypes
import com.pandulapeter.kubrikoCreator.actors.timerName
import com.pandulapeter.kubrikoCreator.actors.valuePropertyReferences
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames
import com.pandulapeter.kubrikoCreator.commands.resources.gameResourcePaths
import com.pandulapeter.kubrikoCreator.foundation.ColorHex

/**
 * Whether every number [this] Block takes is finite and, where a field allows only some, within them. A Property's value
 * or an edge can't be checked before the game runs, so the generated code keeps it within them instead.
 */
internal val BlockDefinition.areNumbersValid
    get() = numberValues.all { it.isFinite } && when (this) {
        is BlockDefinition.If -> condition.leaves.all { (it as? ConditionDefinition.Chance)?.percent?.let(NumberLimits.PERCENT::contains) ?: true }
        is BlockDefinition.Repeat -> times in NumberLimits.NON_NEGATIVE && times.isWholeWhenFixed
        is BlockDefinition.StartTimer -> seconds in NumberLimits.NON_NEGATIVE
        is BlockDefinition.Animate -> seconds in NumberLimits.NON_NEGATIVE
        is BlockDefinition.SetFrame -> frame in NumberLimits.NON_NEGATIVE && frame.isWholeWhenFixed
        is BlockDefinition.SetVelocity, is BlockDefinition.AddToVelocity, is BlockDefinition.MoveInDirection, is BlockDefinition.MoveWithKeys, is BlockDefinition.JumpTo, is BlockDefinition.AddActor,
        is BlockDefinition.MoveTowardsNearest, is BlockDefinition.MoveTowardsOther, is BlockDefinition.SetNumber, is BlockDefinition.ChangeNumber, is BlockDefinition.SetAnimation,
        is BlockDefinition.Stop, BlockDefinition.RunParentEvent, BlockDefinition.BounceOffEdge, BlockDefinition.RemoveSelf, BlockDefinition.BounceOffOther, BlockDefinition.RemoveOther,
        is BlockDefinition.SetText, is BlockDefinition.SetToggle, is BlockDefinition.SetColorProperty, is ListBlock, is BlockDefinition.StopTimer, BlockDefinition.Else, BlockDefinition.End, is BlockDefinition.WithActors,
        is BlockDefinition.Log, is BlockDefinition.Kotlin, is BlockDefinition.GoToScene, BlockDefinition.RestartScene, is BlockDefinition.PauseGame,
        is BlockDefinition.PlaySound, is BlockDefinition.PlayMusic, BlockDefinition.StopMusic, is BlockDefinition.SetColor, is BlockDefinition.SetOpacity,
        is BlockDefinition.ChangeOpacity, CameraBlock.FollowWithCamera, is CameraBlock.MoveCamera, is CameraBlock.ShakeCamera, is CameraBlock.ZoomCamera,
        is BlockDefinition.SetSize, is BlockDefinition.SetScale, is BlockDefinition.ChangeScale, is BlockDefinition.CallBlock, is BlockDefinition.SendEvent,
        is BlockDefinition.ResultNumber, is BlockDefinition.ResultText, is BlockDefinition.ResultToggle,
        -> true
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
        is BlockDefinition.MoveInDirection, is BlockDefinition.MoveWithKeys, is BlockDefinition.MoveTowardsNearest, is BlockDefinition.MoveTowardsOther, is BlockDefinition.SetNumber, is BlockDefinition.ChangeNumber, is BlockDefinition.SetAnimation,
        is BlockDefinition.If, is BlockDefinition.Repeat, is BlockDefinition.StartTimer, is BlockDefinition.SetFrame,
        is BlockDefinition.Stop, BlockDefinition.RunParentEvent, BlockDefinition.BounceOffEdge, BlockDefinition.RemoveSelf, BlockDefinition.BounceOffOther, BlockDefinition.RemoveOther,
        is BlockDefinition.SetText, is BlockDefinition.SetToggle, is BlockDefinition.SetColorProperty, is ListBlock, is BlockDefinition.StopTimer, BlockDefinition.Else, BlockDefinition.End, is BlockDefinition.WithActors,
        is BlockDefinition.Log, is BlockDefinition.Kotlin, is BlockDefinition.GoToScene, BlockDefinition.RestartScene, is BlockDefinition.PauseGame,
        is BlockDefinition.PlaySound, is BlockDefinition.PlayMusic, BlockDefinition.StopMusic, is BlockDefinition.SetColor, is BlockDefinition.SetOpacity,
        is BlockDefinition.ChangeOpacity, CameraBlock.FollowWithCamera, is CameraBlock.ShakeCamera, is CameraBlock.ZoomCamera,
        is BlockDefinition.SetSize, is BlockDefinition.SetScale, is BlockDefinition.ChangeScale, is BlockDefinition.CallBlock, is BlockDefinition.SendEvent,
        is BlockDefinition.ResultNumber, is BlockDefinition.ResultText, is BlockDefinition.ResultToggle,
        -> numberValues.none { it.isBetweenAcross }
    }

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
        is BlockDefinition.If -> condition.leaves.mapNotNull { (it as? ConditionDefinition.ActorCount)?.value ?: (it as? ConditionDefinition.Distance)?.value ?: (it as? ConditionDefinition.ListCount)?.value }
        else -> emptyList()
    }

private val NumberValue.isWholeWhenFixed get() = this !is NumberValue.Fixed || value == value.toLong().toFloat()
