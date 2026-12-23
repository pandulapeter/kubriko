/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.scenes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.components.NumberField
import com.pandulapeter.kubrikoCreator.ui.components.WithTooltip
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.scene_inspector_mixed
import kubriko.creator.generated.resources.scene_inspector_mixed_short
import kubriko.creator.generated.resources.scene_inspector_mixed_with_hint
import org.jetbrains.compose.resources.stringResource

/**
 * Two numbers that belong together side by side, one the selected Actors have different values of (null) showing a dash,
 * since half a panel has no room for more, and saying so in its tooltip, before the [hint] both have, if any.
 */
@Composable
internal fun NumberPair(
    firstLabel: String,
    first: Float?,
    onFirstChange: (Float) -> Unit,
    secondLabel: String,
    second: Float?,
    onSecondChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    hint: String? = null,
    isValid: (Float) -> Boolean = { true },
) = Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
) {
    PairedNumber(firstLabel, first, onFirstChange, hint, isValid, Modifier.weight(1f))
    PairedNumber(secondLabel, second, onSecondChange, hint, isValid, Modifier.weight(1f))
}

@Composable
private fun PairedNumber(
    label: String,
    value: Float?,
    onChange: (Float) -> Unit,
    hint: String?,
    isValid: (Float) -> Boolean,
    modifier: Modifier,
) {
    val tooltip = when {
        value != null -> hint
        hint != null -> stringResource(Res.string.scene_inspector_mixed_with_hint, hint)
        else -> stringResource(Res.string.scene_inspector_mixed)
    }
    WithTooltip(label = tooltip, modifier = modifier) {
        NumberField(label = label, value = value, onValueChange = onChange, placeholder = stringResource(Res.string.scene_inspector_mixed_short), isValid = isValid)
    }
}
