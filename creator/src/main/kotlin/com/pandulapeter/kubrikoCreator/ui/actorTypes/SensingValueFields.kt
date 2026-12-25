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

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.NumberRole
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.event_collision_choose
import kubriko.creator.generated.resources.number_value_actors_within_of
import kubriko.creator.generated.resources.number_value_direction_to_of
import kubriko.creator.generated.resources.number_value_distance_to_of
import kubriko.creator.generated.resources.number_value_nearest
import kubriko.creator.generated.resources.number_value_within
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What a number sensing the Actors around the Actor ([NumberValue.Sensing]) senses: whose distance or direction it is
 * (the nearest Actor of a type, or the other Actor), or which Actors it counts within which distance.
 */
@Composable
internal fun SensingValueFields(
    label: StringResource,
    value: NumberValue.Sensing,
    scope: BlockScope,
    onValueChange: (NumberValue) -> Unit,
) {
    Text(
        text = stringResource(value.title, stringResource(label)),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    when (value) {
        is NumberValue.DistanceTo -> SensedActorChoice(value.actorType, scope) { onValueChange(NumberValue.DistanceTo(it)) }
        is NumberValue.DirectionTo -> SensedActorChoice(value.actorType, scope) { onValueChange(NumberValue.DirectionTo(it)) }
        is NumberValue.ActorsWithin -> {
            ActorTypeChoice(value.actorType, scope.actorTypeNames) { onValueChange(value.copy(actorType = it)) }
            NumberValueField(
                label = Res.string.number_value_within,
                value = value.distance,
                scope = scope,
                role = NumberRole.DISTANCE,
                onValueChange = { onValueChange(value.copy(distance = it)) },
            )
        }
    }
}

/**
 * The nearest Actor of one of the project's Actor types, a member of the cast, or the other Actor (null) where there is one; a type that is gone,
 * or the other Actor where there is none, shows as missing.
 */
@Composable
private fun SensedActorChoice(
    actorType: String?,
    scope: BlockScope,
    onSelected: (String?) -> Unit,
) {
    val options = (if (scope.otherActor != null) listOf(null) else emptyList()) + scope.actorNames
    val isMissing = actorType !in options && actorType?.isEmpty() != true
    val text = @Composable { type: String? -> type?.let { if (it in scope.cast) it else stringResource(Res.string.number_value_nearest, it) } ?: otherActorText(scope) }
    SearchableChoiceButton(
        label = when {
            actorType?.isEmpty() == true -> stringResource(Res.string.event_collision_choose)
            isMissing -> missingChoiceLabel(text(actorType))
            else -> text(actorType)
        },
        options = options,
        optionText = { text(it) },
        onSelected = onSelected,
        isMissing = isMissing,
    )
}

private val NumberValue.Sensing.title
    get() = when (this) {
        is NumberValue.DistanceTo -> Res.string.number_value_distance_to_of
        is NumberValue.DirectionTo -> Res.string.number_value_direction_to_of
        is NumberValue.ActorsWithin -> Res.string.number_value_actors_within_of
    }
