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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.StandIn
import com.pandulapeter.kubrikoCreator.ui.hint
import com.pandulapeter.kubrikoCreator.ui.title
import org.jetbrains.compose.resources.stringResource

/**
 * What the definitions [standIn] stands in for are, shown where a type shows its name and appearance.
 */
@Composable
internal fun StandInHeader(standIn: StandIn) = Row(
    modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Column(
        modifier = Modifier.weight(1f),
    ) {
        Text(
            text = stringResource(standIn.title),
            style = MaterialTheme.typography.titleSmall,
        )
        Text(
            text = stringResource(standIn.hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    PageViewButton()
}
