/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.screenplay

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.LocalPlaceOpening
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.page_beats
import org.jetbrains.compose.resources.stringResource

/**
 * The beats of the story the page called [page] describes, each opening on a click; nothing when no beat names it.
 */
@Composable
internal fun PageBeatsRow(
    page: String,
    modifier: Modifier = Modifier,
) {
    val beats = LocalBeatsOfPages.current[page].orEmpty()
    if (beats.isEmpty()) return
    val opening = LocalPlaceOpening.current
    FlowRow(
        modifier = modifier,
        itemVerticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            modifier = Modifier.padding(end = 2.dp),
            text = stringResource(Res.string.page_beats),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        beats.forEach { beat ->
            TextButton(
                modifier = Modifier.heightIn(max = 28.dp),
                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                enabled = opening.canOpen(beat.target),
                onClick = { opening.open(beat.target) },
            ) {
                Text(text = beat.name, style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}
