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
import kubriko.creator.generated.resources.routine_choose
import org.jetbrains.compose.resources.stringResource

/**
 * Which of [routineNames] (the routines of the type's family) a Start or Stop routine Block names, empty while none is
 * chosen.
 */
@Composable
internal fun RoutineChoice(
    routine: String,
    routineNames: List<String>,
    onSelected: (String) -> Unit,
) = SearchableChoiceButton(
    label = if (isMissingChoice(routine, routineNames)) missingChoiceLabel(routine) else routine.ifEmpty { stringResource(Res.string.routine_choose) },
    options = routineNames,
    optionText = { it },
    onSelected = onSelected,
    isMissing = isMissingChoice(routine, routineNames),
)
