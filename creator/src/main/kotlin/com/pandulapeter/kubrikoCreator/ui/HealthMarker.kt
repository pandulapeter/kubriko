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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.ui.components.WithTooltip

/**
 * A quiet dot saying that something about a sidebar row, or in the closed folder it is of, is worth a look, in the color
 * of a problem when there is one, with how many there are in its tooltip and read with the row; nothing without [findings].
 */
@Composable
internal fun HealthMarker(findings: List<HealthFinding>) {
    if (findings.isEmpty()) return
    val summary = remember(findings) { findings.summary() }
    val counts = summary.countsText()
    WithTooltip(label = counts) {
        Box(Modifier.readAs(counts).padding(4.dp).size(6.dp).background(if (summary.problems.isEmpty()) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.error, CircleShape))
    }
}
