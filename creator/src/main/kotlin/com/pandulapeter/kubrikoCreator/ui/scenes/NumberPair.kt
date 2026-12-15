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
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.scene_inspector_mixed
import org.jetbrains.compose.resources.stringResource

/**
 * Two numbers that belong together side by side, one the selected Actors have different values of (null) saying so.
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
    isValid: (Float) -> Boolean = { true },
) = Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
) {
    val mixed = stringResource(Res.string.scene_inspector_mixed)
    NumberField(modifier = Modifier.weight(1f), label = firstLabel, value = first, onValueChange = onFirstChange, placeholder = mixed, isValid = isValid)
    NumberField(modifier = Modifier.weight(1f), label = secondLabel, value = second, onValueChange = onSecondChange, placeholder = mixed, isValid = isValid)
}
