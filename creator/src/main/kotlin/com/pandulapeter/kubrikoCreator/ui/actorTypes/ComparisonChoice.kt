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
import com.pandulapeter.kubrikoCreator.actors.Comparison
import com.pandulapeter.kubrikoCreator.ui.components.MenuButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.condition_comparison_greater
import kubriko.creator.generated.resources.condition_comparison_greater_or_equal
import kubriko.creator.generated.resources.condition_comparison_less
import kubriko.creator.generated.resources.condition_comparison_less_or_equal
import kubriko.creator.generated.resources.condition_is
import kubriko.creator.generated.resources.condition_is_not
import org.jetbrains.compose.resources.stringResource

/**
 * How a condition compares a number with its value.
 */
@Composable
internal fun ComparisonChoice(
    comparison: Comparison,
    onSelected: (Comparison) -> Unit,
) = MenuButton(
    label = stringResource(comparison.title),
    options = Comparison.entries,
    optionText = { stringResource(it.title) },
    onSelected = onSelected,
)

private val Comparison.title
    get() = when (this) {
        Comparison.LESS -> Res.string.condition_comparison_less
        Comparison.LESS_OR_EQUAL -> Res.string.condition_comparison_less_or_equal
        Comparison.EQUAL -> Res.string.condition_is
        Comparison.NOT_EQUAL -> Res.string.condition_is_not
        Comparison.GREATER_OR_EQUAL -> Res.string.condition_comparison_greater_or_equal
        Comparison.GREATER -> Res.string.condition_comparison_greater
    }
