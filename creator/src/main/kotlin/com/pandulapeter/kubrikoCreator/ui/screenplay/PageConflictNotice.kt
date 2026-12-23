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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.components.MarkdownText
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_keep_mine
import kubriko.creator.generated.resources.action_load_change
import kubriko.creator.generated.resources.page_conflict_changed
import kubriko.creator.generated.resources.page_conflict_note
import kubriko.creator.generated.resources.page_conflict_removed
import org.jetbrains.compose.resources.stringResource

/**
 * Tells, above the chunk being typed into, that it was changed elsewhere meanwhile, showing [theirs], what it was changed
 * to (empty if it was removed), for the user to choose between the two. Its buttons leave the focus in the chunk, since
 * leaving that ends the typing.
 */
@Composable
internal fun PageConflictNotice(
    theirs: String,
    links: PageLinksState?,
    onKeepMine: () -> Unit,
    onLoadTheirs: () -> Unit,
) = Column(
    modifier = Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(6.dp))
        .padding(horizontal = 12.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(if (theirs.isEmpty()) Res.string.page_conflict_removed else Res.string.page_conflict_changed),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
            Text(
                text = stringResource(Res.string.page_conflict_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer,
            )
        }
        TextButton(modifier = Modifier.focusProperties { canFocus = false }, onClick = onKeepMine) { Text(stringResource(Res.string.action_keep_mine)) }
        TextButton(modifier = Modifier.focusProperties { canFocus = false }, onClick = onLoadTheirs) { Text(stringResource(Res.string.action_load_change)) }
    }
    if (theirs.isNotEmpty()) {
        MarkdownText(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerLow, RoundedCornerShape(6.dp))
                .padding(horizontal = 8.dp, vertical = 6.dp),
            text = theirs,
            links = links,
        )
    }
}
