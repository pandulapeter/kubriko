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
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.NumberRole
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.ListItemKeys
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_parameter_speed
import kubriko.creator.generated.resources.block_patrol_add_place
import kubriko.creator.generated.resources.block_patrol_remove_place
import kubriko.creator.generated.resources.block_velocity_unit
import kubriko.creator.generated.resources.ic_add
import kubriko.creator.generated.resources.ic_close

/**
 * The places of a patrol, in the order it walks to them, each removable while there are several, a button adding another,
 * and the speed.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PatrolParameters(
    block: MovingBlock.Patrol,
    scope: BlockScope,
    onBlockChange: (BlockDefinition) -> Unit,
) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    val itemKeys = remember { ListItemKeys<PlaceValue>() }
    val keys = remember(itemKeys, block.places) { itemKeys.update(block.places) }
    block.places.forEachIndexed { index, place ->
        key(keys[index]) {
            PlaceRow(
                place = place,
                scope = scope,
                isRemovable = block.places.size > 1,
                onPlaceChange = { changed -> onBlockChange(block.copy(places = block.places.toMutableList().also { it[index] = changed })) },
                onRemove = { onBlockChange(block.copy(places = block.places.filterIndexed { other, _ -> other != index })) },
            )
        }
    }
    IconActionButton(
        icon = Res.drawable.ic_add,
        label = Res.string.block_patrol_add_place,
        onClick = { onBlockChange(block.copy(places = block.places + PlaceValue.Point())) },
    )
    NumberValueField(
        label = Res.string.block_parameter_speed,
        value = block.speed,
        scope = scope,
        role = NumberRole.PACE,
        onValueChange = { onBlockChange(block.copy(speed = it)) },
    )
    UnitText(Res.string.block_velocity_unit)
}

@Composable
private fun PlaceRow(
    place: PlaceValue,
    scope: BlockScope,
    isRemovable: Boolean,
    onPlaceChange: (PlaceValue) -> Unit,
    onRemove: () -> Unit,
) = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    PlaceValueField(place, scope, onPlaceChange)
    if (isRemovable) {
        IconActionButton(
            icon = Res.drawable.ic_close,
            label = Res.string.block_patrol_remove_place,
            onClick = onRemove,
        )
    }
}
