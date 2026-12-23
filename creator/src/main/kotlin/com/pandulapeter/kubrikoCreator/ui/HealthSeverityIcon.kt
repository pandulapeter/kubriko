/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.ic_hint
import kubriko.creator.generated.resources.ic_warning
import org.jetbrains.compose.resources.painterResource

/**
 * What tells a problem from a hint, and the only thing of a finding that carries the color of either.
 */
@Composable
internal fun HealthSeverityIcon(
    isProblem: Boolean,
    modifier: Modifier = Modifier,
) = Icon(
    modifier = modifier.size(14.dp),
    painter = painterResource(if (isProblem) Res.drawable.ic_warning else Res.drawable.ic_hint),
    contentDescription = null,
    tint = if (isProblem) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.tertiary,
)
