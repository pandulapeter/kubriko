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
import com.pandulapeter.kubrikoCreator.actors.CarriedActor
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.state_carries
import kubriko.creator.generated.resources.state_carries_nothing
import kubriko.creator.generated.resources.state_carries_nothing_option
import org.jetbrains.compose.resources.stringResource

/**
 * The Actor a state carries, chosen among [actorTypeNames] by its type, or nothing (an empty name).
 */
@Composable
internal fun CarriedActorChoice(
    carried: CarriedActor?,
    actorTypeNames: List<String>,
    onSelected: (actorType: String) -> Unit,
) = SearchableChoiceButton(
    label = carried?.let { stringResource(Res.string.state_carries, it.name, it.actorType) } ?: stringResource(Res.string.state_carries_nothing),
    options = listOf("") + actorTypeNames,
    optionText = { it.ifEmpty { stringResource(Res.string.state_carries_nothing_option) } },
    onSelected = onSelected,
    isMissing = carried != null && carried.actorType !in actorTypeNames,
)

/**
 * What a state calls an Actor of [actorType] it starts carrying: the type's name starting lowercase, unless it carried
 * one already, whose name it keeps.
 */
internal fun carriedNameFor(actorType: String, carried: CarriedActor?): String = carried?.name ?: actorType.replaceFirstChar { it.lowercase() }
