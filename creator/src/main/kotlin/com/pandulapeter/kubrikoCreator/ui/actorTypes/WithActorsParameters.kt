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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.WhichActors
import com.pandulapeter.kubrikoCreator.ui.components.MenuButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.with_actors_every
import kubriko.creator.generated.resources.with_actors_name
import kubriko.creator.generated.resources.with_actors_named
import kubriko.creator.generated.resources.with_actors_nearest
import kubriko.creator.generated.resources.with_actors_random
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Which Actors a With Actors section runs for, and their type.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun WithActorsParameters(
    block: BlockDefinition.WithActors,
    scope: BlockScope,
    onBlockChange: (BlockDefinition) -> Unit,
) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalArrangement = Arrangement.spacedBy(4.dp),
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    MenuButton(
        label = stringResource(block.which.title),
        options = whichActorsOffered(scope, block.which),
        optionText = { stringResource(it.title) },
        onSelected = { onBlockChange(block.copy(which = it, name = if (it == WhichActors.NAMED) block.name ?: TextValue.Fixed("") else null)) },
    )
    ActorTypeChoice(block.actorType, scope.actorTypeNames) { onBlockChange(block.copy(actorType = it)) }
    if (block.which == WhichActors.NAMED) {
        Text(text = stringResource(Res.string.with_actors_name), style = MaterialTheme.typography.bodyMedium)
        TextValueField(block.name ?: TextValue.Fixed(""), scope, fieldWidth = 140.dp) { onBlockChange(block.copy(name = it)) }
    }
}

/**
 * Which Actors a section in [scope] can run for: the nearest only to an Actor; [current] stays offered, so a misplaced
 * choice still shows as chosen.
 */
internal fun whichActorsOffered(scope: BlockScope, current: WhichActors) = WhichActors.entries.filter { it == current || it != WhichActors.NEAREST || scope.kind == BlockTypeKind.ACTOR }

internal val WhichActors.title: StringResource
    get() = when (this) {
        WhichActors.EVERY -> Res.string.with_actors_every
        WhichActors.NEAREST -> Res.string.with_actors_nearest
        WhichActors.RANDOM -> Res.string.with_actors_random
        WhichActors.NAMED -> Res.string.with_actors_named
    }
