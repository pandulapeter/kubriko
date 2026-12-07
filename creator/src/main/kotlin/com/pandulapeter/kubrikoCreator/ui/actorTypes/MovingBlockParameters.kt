/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.NumberLimits
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_follow_distance
import kubriko.creator.generated.resources.block_keep_away_distance
import kubriko.creator.generated.resources.block_parameter_speed
import kubriko.creator.generated.resources.block_seconds_unit
import kubriko.creator.generated.resources.block_turn_speed_unit
import kubriko.creator.generated.resources.block_units_unit
import kubriko.creator.generated.resources.block_velocity_unit
import kubriko.creator.generated.resources.block_wander_distance
import kubriko.creator.generated.resources.block_wander_pause

/**
 * Where a Block moving or turning the Actor in relation to a place goes, how near it keeps to it or how far from it, at which speed,
 * and how long a wander pauses at each point.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun MovingBlockParameters(
    block: MovingBlock.ToPlace,
    scope: BlockScope,
    onBlockChange: (BlockDefinition) -> Unit,
) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    PlaceValueField(block.place, scope) { onBlockChange(block.withPlace(it)) }
    block.distance?.let { distance ->
        NumberValueField(
            label = when (block) {
                is MovingBlock.KeepAway -> Res.string.block_keep_away_distance
                is MovingBlock.Wander -> Res.string.block_wander_distance
                else -> Res.string.block_follow_distance
            },
            value = distance,
            scope = scope,
            onValueChange = { onBlockChange(block.withDistance(it)) },
            offersEdges = false,
            limits = NumberLimits.NON_NEGATIVE,
        )
        UnitText(Res.string.block_units_unit)
    }
    NumberValueField(
        label = Res.string.block_parameter_speed,
        value = block.speed,
        scope = scope,
        onValueChange = { onBlockChange(block.withSpeed(it)) },
        offersEdges = false,
        limits = NumberLimits.NON_NEGATIVE,
    )
    UnitText(if (block is MovingBlock.TurnTowards) Res.string.block_turn_speed_unit else Res.string.block_velocity_unit)
    if (block is MovingBlock.Wander) {
        NumberValueField(
            label = Res.string.block_wander_pause,
            value = block.pauseSeconds,
            scope = scope,
            onValueChange = { onBlockChange(block.copy(pauseSeconds = it)) },
            offersEdges = false,
            limits = NumberLimits.NON_NEGATIVE,
        )
        UnitText(Res.string.block_seconds_unit)
    }
}

private val MovingBlock.ToPlace.distance
    get() = when (this) {
        is MovingBlock.KeepingDistance -> distance
        is MovingBlock.Wander -> distance
        is MovingBlock.WalkTo, is MovingBlock.TurnTowards -> null
    }

private fun MovingBlock.ToPlace.withPlace(place: PlaceValue) = when (this) {
    is MovingBlock.WalkTo -> copy(place = place)
    is MovingBlock.Follow -> copy(place = place)
    is MovingBlock.KeepAway -> copy(place = place)
    is MovingBlock.Wander -> copy(place = place)
    is MovingBlock.TurnTowards -> copy(place = place)
}

private fun MovingBlock.ToPlace.withSpeed(speed: NumberValue) = when (this) {
    is MovingBlock.WalkTo -> copy(speed = speed)
    is MovingBlock.Follow -> copy(speed = speed)
    is MovingBlock.KeepAway -> copy(speed = speed)
    is MovingBlock.Wander -> copy(speed = speed)
    is MovingBlock.TurnTowards -> copy(speed = speed)
}

private fun MovingBlock.ToPlace.withDistance(distance: NumberValue) = when (this) {
    is MovingBlock.Follow -> copy(distance = distance)
    is MovingBlock.KeepAway -> copy(distance = distance)
    is MovingBlock.Wander -> copy(distance = distance)
    is MovingBlock.WalkTo, is MovingBlock.TurnTowards -> this
}
