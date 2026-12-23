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

import androidx.compose.runtime.Composable
import com.pandulapeter.kubrikoCreator.actors.Axis
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberRole
import com.pandulapeter.kubrikoCreator.ui.components.MenuButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_parameter_value
import kubriko.creator.generated.resources.condition_axis_horizontal
import kubriko.creator.generated.resources.condition_axis_vertical
import org.jetbrains.compose.resources.stringResource

/**
 * The parts of a condition about the Actor and the Actors around it: its velocity, the distance to the nearest Actor of
 * a type, or how many Actors of a type there are.
 */
@Composable
internal fun ActorConditionParameters(
    condition: ConditionDefinition,
    scope: BlockScope,
    onConditionChange: (ConditionDefinition) -> Unit,
) {
    when (condition) {
        is ConditionDefinition.Velocity -> {
            MenuButton(
                label = stringResource(condition.axis.title),
                options = Axis.entries,
                optionText = { stringResource(it.title) },
                onSelected = { onConditionChange(condition.copy(axis = it)) },
            )
            ComparisonChoice(condition.comparison) { onConditionChange(condition.copy(comparison = it)) }
            NumberValueField(
                label = Res.string.block_parameter_value,
                value = condition.value,
                scope = scope,
                role = NumberRole.VALUE,
                onValueChange = { onConditionChange(condition.copy(value = it)) },
            )
        }
        is ConditionDefinition.Distance -> {
            ActorTypeValueField(condition.actorType, scope) { onConditionChange(condition.copy(actorType = it)) }
            ComparisonChoice(condition.comparison) { onConditionChange(condition.copy(comparison = it)) }
            NumberValueField(
                label = Res.string.block_parameter_value,
                value = condition.value,
                scope = scope,
                role = NumberRole.MEASURE,
                onValueChange = { onConditionChange(condition.copy(value = it)) },
            )
        }
        is ConditionDefinition.ActorCount -> {
            ActorTypeChoice(
                actorType = condition.actorType,
                actorTypeNames = scope.actorTypeNames,
                onSelected = { onConditionChange(condition.copy(actorType = it)) },
            )
            ComparisonChoice(condition.comparison) { onConditionChange(condition.copy(comparison = it)) }
            NumberValueField(
                label = Res.string.block_parameter_value,
                value = condition.value,
                scope = scope,
                role = NumberRole.MEASURE,
                onValueChange = { onConditionChange(condition.copy(value = it)) },
            )
        }
        else -> Unit
    }
}

private val Axis.title
    get() = when (this) {
        Axis.HORIZONTAL -> Res.string.condition_axis_horizontal
        Axis.VERTICAL -> Res.string.condition_axis_vertical
    }
