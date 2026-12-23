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
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberRole
import com.pandulapeter.kubrikoCreator.actors.propertyReference
import com.pandulapeter.kubrikoCreator.actors.withPropertyReference
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_parameter_value
import kubriko.creator.generated.resources.condition_holds
import kubriko.creator.generated.resources.condition_holds_not

/**
 * The parts of a condition about a list Property: which one, then the value it holds or not, or what its number of items
 * is compared with.
 */
@Composable
internal fun ListConditionParameters(
    condition: ConditionDefinition,
    scope: BlockScope,
    isForText: Boolean,
    onConditionChange: (ConditionDefinition) -> Unit,
) {
    val reference = condition.propertyReference ?: return
    PropertyChoice(reference, scope) { onConditionChange(condition.withPropertyReference(it.manager, it.name)) }
    when (condition) {
        is ConditionDefinition.NumberList -> {
            YesNoChoice(condition.isHeld, Res.string.condition_holds, Res.string.condition_holds_not) { onConditionChange(condition.copy(isHeld = it)) }
            NumberValueField(
                label = Res.string.block_parameter_value,
                value = condition.value,
                scope = scope,
                role = NumberRole.VALUE,
                onValueChange = { onConditionChange(condition.copy(value = it)) },
                offersEdges = !isForText,
                offersRandom = !isForText,
                offersResults = !isForText,
            )
        }
        is ConditionDefinition.TextList -> {
            YesNoChoice(condition.isHeld, Res.string.condition_holds, Res.string.condition_holds_not) { onConditionChange(condition.copy(isHeld = it)) }
            TextValueField(condition.value, scope, fieldWidth = 140.dp, offersResults = !isForText) { onConditionChange(condition.copy(value = it)) }
        }
        is ConditionDefinition.ListCount -> {
            ComparisonChoice(condition.comparison) { onConditionChange(condition.copy(comparison = it)) }
            NumberValueField(
                label = Res.string.block_parameter_value,
                value = condition.value,
                scope = scope,
                role = NumberRole.MEASURE,
                onValueChange = { onConditionChange(condition.copy(value = it)) },
                offersRandom = !isForText,
                offersResults = !isForText,
            )
        }
        else -> Unit
    }
}
