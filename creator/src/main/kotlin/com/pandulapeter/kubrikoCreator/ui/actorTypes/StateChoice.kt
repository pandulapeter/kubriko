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
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.state_choose
import kubriko.creator.generated.resources.state_every
import org.jetbrains.compose.resources.stringResource

/**
 * Which of [stateNames] (the states of the type's family line) an Event or a Block is about, empty while none is
 * chosen; with [isEveryStateOffered], empty is offered too, as an Event running in every state.
 */
@Composable
internal fun StateChoice(
    state: String,
    stateNames: List<String>,
    onSelected: (String) -> Unit,
    isEveryStateOffered: Boolean = false,
) = SearchableChoiceButton(
    label = when {
        isMissingChoice(state, stateNames) -> missingChoiceLabel(state)
        state.isEmpty() && isEveryStateOffered -> stringResource(Res.string.state_every)
        else -> state.ifEmpty { stringResource(Res.string.state_choose) }
    },
    options = if (isEveryStateOffered) listOf("") + stateNames else stateNames,
    optionText = { it.ifEmpty { stringResource(Res.string.state_every) } },
    onSelected = onSelected,
    isMissing = isMissingChoice(state, stateNames),
)
