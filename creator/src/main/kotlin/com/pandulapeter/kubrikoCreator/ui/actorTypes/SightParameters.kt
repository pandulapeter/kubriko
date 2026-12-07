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

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberLimits
import com.pandulapeter.kubrikoCreator.ui.components.ItemListField
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_add_sight_blocker
import kubriko.creator.generated.resources.action_remove_sight_blocker
import kubriko.creator.generated.resources.condition_can_see_angle
import kubriko.creator.generated.resources.condition_can_see_blocked_by
import kubriko.creator.generated.resources.condition_can_see_distance
import kubriko.creator.generated.resources.condition_can_see_facing
import kubriko.creator.generated.resources.ic_add
import org.jetbrains.compose.resources.stringResource

/**
 * The parts of a condition telling whether the Actor can see an Actor of a type: the type, how far and how wide it sees,
 * the direction it faces, and the types whose Actors block its sight.
 */
@Composable
internal fun SightParameters(
    condition: ConditionDefinition.CanSee,
    scope: BlockScope,
    onConditionChange: (ConditionDefinition) -> Unit,
) {
    ActorTypeChoice(
        actorType = condition.actorType,
        actorTypeNames = scope.actorTypeNames,
        onSelected = { onConditionChange(condition.copy(actorType = it)) },
    )
    NumberValueField(
        label = Res.string.condition_can_see_distance,
        value = condition.distance,
        scope = scope,
        onValueChange = { onConditionChange(condition.copy(distance = it)) },
        offersEdges = false,
        limits = NumberLimits.NON_NEGATIVE,
    )
    NumberValueField(
        label = Res.string.condition_can_see_angle,
        value = condition.angle,
        scope = scope,
        onValueChange = { onConditionChange(condition.copy(angle = it)) },
        offersEdges = false,
        limits = NumberLimits.NON_NEGATIVE,
    )
    NumberValueField(
        label = Res.string.condition_can_see_facing,
        value = condition.facing,
        scope = scope,
        onValueChange = { onConditionChange(condition.copy(facing = it)) },
        offersEdges = false,
    )
    ItemListField(
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(Res.string.condition_can_see_blocked_by),
        items = condition.blockedBy,
        newItem = newBlockerOf(condition, scope.actorTypeNames, scope.typeName),
        addIcon = Res.drawable.ic_add,
        addLabel = Res.string.action_add_sight_blocker,
        removeLabel = Res.string.action_remove_sight_blocker,
        onItemsChange = { onConditionChange(condition.copy(blockedBy = it)) },
        itemField = { blocker, onBlockerChange ->
            ActorTypeChoice(
                actorType = blocker,
                actorTypeNames = scope.actorTypeNames,
                onSelected = onBlockerChange,
            )
        },
    )
}

/**
 * The Actor type a new row of [condition]'s blocking types starts with, so none is ever saved without one: the first of
 * [actorTypeNames] that isn't the looking Actor's own type ([ownType]), the one it looks for, or already blocking, or,
 * with none left, the first of them.
 */
internal fun newBlockerOf(condition: ConditionDefinition.CanSee, actorTypeNames: List<String>, ownType: String): String =
    actorTypeNames.firstOrNull { it != ownType && it != condition.actorType && it !in condition.blockedBy } ?: actorTypeNames.firstOrNull().orEmpty()
