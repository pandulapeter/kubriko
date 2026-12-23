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
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.Axis
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.NumberRole
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.PropertyReference
import com.pandulapeter.kubrikoCreator.actors.SceneEdge
import com.pandulapeter.kubrikoCreator.actors.call
import com.pandulapeter.kubrikoCreator.ui.components.MenuButton
import com.pandulapeter.kubrikoCreator.ui.components.NumberField
import com.pandulapeter.kubrikoCreator.ui.components.ValueKindButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.ic_actor_type
import kubriko.creator.generated.resources.ic_custom_block
import kubriko.creator.generated.resources.ic_direction
import kubriko.creator.generated.resources.ic_edge
import kubriko.creator.generated.resources.ic_list
import kubriko.creator.generated.resources.ic_move_towards
import kubriko.creator.generated.resources.ic_number
import kubriko.creator.generated.resources.ic_property
import kubriko.creator.generated.resources.ic_random
import kubriko.creator.generated.resources.ic_timer
import kubriko.creator.generated.resources.number_value_actors_within
import kubriko.creator.generated.resources.number_value_between_edges
import kubriko.creator.generated.resources.number_value_count
import kubriko.creator.generated.resources.number_value_direction_to
import kubriko.creator.generated.resources.number_value_distance_to
import kubriko.creator.generated.resources.number_value_edge
import kubriko.creator.generated.resources.number_value_fixed
import kubriko.creator.generated.resources.number_value_from
import kubriko.creator.generated.resources.number_value_kind
import kubriko.creator.generated.resources.number_value_offset
import kubriko.creator.generated.resources.number_value_property
import kubriko.creator.generated.resources.number_value_random
import kubriko.creator.generated.resources.number_value_random_whole
import kubriko.creator.generated.resources.number_value_time_in_state
import kubriko.creator.generated.resources.number_value_time_in_state_of
import kubriko.creator.generated.resources.number_value_to
import kubriko.creator.generated.resources.scene_edge_bottom
import kubriko.creator.generated.resources.scene_edge_left
import kubriko.creator.generated.resources.scene_edge_right
import kubriko.creator.generated.resources.scene_edge_top
import kubriko.creator.generated.resources.value_item
import kubriko.creator.generated.resources.value_result
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * A number a Block takes ([NumberValue]): a button showing its kind, which offers the others, then a number, the two a
 * random number is drawn between, which of the number Properties in [scope] it reads, an edge of the Scene (or two)
 * with what is added to it, whose time in its state it reads, or what the Actor senses of the Actors around it.
 *
 * @param role What the field is for: whether it takes only whole numbers, which edges it offers, and which numbers it takes,
 *   a number typed outside them being shown as an error and not reported, and a kind chosen for it starting within them.
 * @param offersEdges False for a field whose [role] takes edges but that has none to offer, in a text's condition.
 * @param offersRandom False for a field read on every frame, where a random number would change on every frame.
 * @param offersResults False for a field a text's condition compares with, which only follows Compose state.
 * @param numberWidth How wide each number is, its field growing by its label's width.
 */
@Composable
internal fun NumberValueField(
    label: StringResource,
    value: NumberValue,
    scope: BlockScope,
    role: NumberRole,
    onValueChange: (NumberValue) -> Unit,
    offersEdges: Boolean = role.edges != NumberRole.Edges.NONE,
    offersRandom: Boolean = true,
    offersResults: Boolean = true,
    numberWidth: Dp = NUMBER_WIDTH,
): Unit = Row(
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val isWhole = role.isWhole
    val axis = role.edges.axis
    val limits = role.limits
    fun isAccepted(number: Float) = number in limits && (!isWhole || number == number.toLong().toFloat())
    val kind = NumberValueKind.of(value, isWhole)
    val timeOwners = timeOwnersOf(scope)
    val kindButton: @Composable () -> Unit = {
        ValueKindButton(
            selected = kind,
            label = Res.string.number_value_kind,
            options = NumberValueKind.offeredBy(isWhole, offersEdges, offersRandom, offersResults, offersTimeInState = timeOwners.isNotEmpty(), offersSensing = scope.kind == BlockTypeKind.ACTOR),
            optionText = { stringResource(it.title) },
            optionIcon = { it.icon },
            onSelected = { onValueChange(it.of(value, isWhole, axis, limits, timeOwner = timeOwners.firstOrNull(), sensedType = if (scope.otherActor == null) "" else null)) },
            isInField = kind == NumberValueKind.FIXED,
        )
    }
    if (kind != NumberValueKind.FIXED) kindButton()
    when (value) {
        is NumberValue.Fixed -> NumberField(
            textWidth = numberWidth,
            label = label,
            value = value.value,
            onValueChange = { onValueChange(NumberValue.Fixed(it)) },
            isValid = ::isAccepted,
            leading = kindButton,
        )
        is NumberValue.Random -> {
            FieldName(label)
            NumberField(
                textWidth = numberWidth,
                label = Res.string.number_value_from,
                value = value.from,
                onValueChange = { onValueChange(value.copy(from = it)) },
                isValid = ::isAccepted,
            )
            NumberField(
                textWidth = numberWidth,
                label = Res.string.number_value_to,
                value = value.to,
                onValueChange = { onValueChange(value.copy(to = it)) },
                isValid = ::isAccepted,
            )
        }
        is NumberValue.Property -> {
            FieldName(label)
            PropertyChoice(PropertyReference(value.property, PropertyKind.NUMBER, value.manager), scope) {
                onValueChange(NumberValue.Property(property = it.name, manager = it.manager))
            }
        }
        is NumberValue.Item -> {
            FieldName(label)
            ListItemFields(
                list = PropertyReference(value.property, PropertyKind.NUMBER_LIST, value.manager),
                position = value.position,
                scope = scope,
                offersRandom = offersRandom,
                offersResults = offersResults,
                onListChange = { onValueChange(value.copy(property = it.name, manager = it.manager)) },
                onPositionChange = { onValueChange(value.copy(position = it)) },
            )
        }
        is NumberValue.Count -> {
            FieldName(label)
            PropertyChoice(PropertyReference.ofAnyList(value.property, value.manager), scope) {
                onValueChange(NumberValue.Count(property = it.name, manager = it.manager))
            }
        }
        is NumberValue.Edge -> {
            FieldName(label)
            EdgeWithOffset(value.edge, value.offset, axis, numberWidth) { edge, offset -> onValueChange(NumberValue.Edge(edge, offset)) }
        }
        is NumberValue.BetweenEdges -> {
            FieldName(label)
            FieldName(Res.string.number_value_from)
            EdgeWithOffset(value.from, value.fromOffset, axis, numberWidth) { edge, offset ->
                onValueChange(value.copy(from = edge, fromOffset = offset, to = if (edge.axis == value.to.axis) value.to else edge.opposite))
            }
            FieldName(Res.string.number_value_to)
            EdgeWithOffset(value.to, value.toOffset, axis ?: value.from.axis, numberWidth) { edge, offset -> onValueChange(value.copy(to = edge, toOffset = offset)) }
        }
        is NumberValue.Result -> {
            FieldName(label)
            CustomBlockCallFields(value.call, CustomBlockResult.NUMBER, scope) { onValueChange(value.withCall(it)) }
        }
        is NumberValue.TimeInState -> {
            Text(
                text = stringResource(Res.string.number_value_time_in_state_of, stringResource(label)),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            StateOwnerChoice(value.actorType, scope, timeOwners) { onValueChange(NumberValue.TimeInState(it)) }
        }
        is NumberValue.Sensing -> SensingValueFields(label, value, scope, onValueChange)
    }
}

/**
 * Which edge of the Scene, of [axis] when it is known, and the offset added to where it is.
 */
@Composable
private fun EdgeWithOffset(
    edge: SceneEdge,
    offset: Float,
    axis: Axis?,
    numberWidth: Dp,
    onChange: (SceneEdge, Float) -> Unit,
) {
    MenuButton(
        label = stringResource(edge.title),
        options = SceneEdge.entries.filter { axis == null || it.axis == axis },
        optionText = { stringResource(it.title) },
        onSelected = { onChange(it, offset) },
    )
    NumberField(
        textWidth = numberWidth,
        label = Res.string.number_value_offset,
        value = offset,
        onValueChange = { onChange(edge, it) },
    )
}

@Composable
private fun FieldName(label: StringResource) = Text(
    text = stringResource(label),
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

private val NumberValueKind.icon
    get() = when (this) {
        NumberValueKind.FIXED -> Res.drawable.ic_number
        NumberValueKind.RANDOM, NumberValueKind.RANDOM_WHOLE -> Res.drawable.ic_random
        NumberValueKind.PROPERTY -> Res.drawable.ic_property
        NumberValueKind.ITEM, NumberValueKind.COUNT -> Res.drawable.ic_list
        NumberValueKind.EDGE, NumberValueKind.BETWEEN_EDGES -> Res.drawable.ic_edge
        NumberValueKind.RESULT -> Res.drawable.ic_custom_block
        NumberValueKind.TIME_IN_STATE -> Res.drawable.ic_timer
        NumberValueKind.DISTANCE_TO -> Res.drawable.ic_move_towards
        NumberValueKind.DIRECTION_TO -> Res.drawable.ic_direction
        NumberValueKind.ACTORS_WITHIN -> Res.drawable.ic_actor_type
    }

private val NumberValueKind.title
    get() = when (this) {
        NumberValueKind.FIXED -> Res.string.number_value_fixed
        NumberValueKind.RANDOM -> Res.string.number_value_random
        NumberValueKind.RANDOM_WHOLE -> Res.string.number_value_random_whole
        NumberValueKind.PROPERTY -> Res.string.number_value_property
        NumberValueKind.ITEM -> Res.string.value_item
        NumberValueKind.COUNT -> Res.string.number_value_count
        NumberValueKind.EDGE -> Res.string.number_value_edge
        NumberValueKind.BETWEEN_EDGES -> Res.string.number_value_between_edges
        NumberValueKind.RESULT -> Res.string.value_result
        NumberValueKind.TIME_IN_STATE -> Res.string.number_value_time_in_state
        NumberValueKind.DISTANCE_TO -> Res.string.number_value_distance_to
        NumberValueKind.DIRECTION_TO -> Res.string.number_value_direction_to
        NumberValueKind.ACTORS_WITHIN -> Res.string.number_value_actors_within
    }

private val SceneEdge.title
    get() = when (this) {
        SceneEdge.LEFT -> Res.string.scene_edge_left
        SceneEdge.RIGHT -> Res.string.scene_edge_right
        SceneEdge.TOP -> Res.string.scene_edge_top
        SceneEdge.BOTTOM -> Res.string.scene_edge_bottom
    }

/**
 * How wide a Block's number is: room for one such as 1000 or 0.25.
 */
private val NUMBER_WIDTH = 56.dp
