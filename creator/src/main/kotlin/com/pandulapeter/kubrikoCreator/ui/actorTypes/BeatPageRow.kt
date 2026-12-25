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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import com.pandulapeter.kubrikoCreator.ui.screenplay.LocalMentionedIn
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.beat_page
import kubriko.creator.generated.resources.beat_page_none
import kubriko.creator.generated.resources.beat_page_open
import kubriko.creator.generated.resources.ic_page
import org.jetbrains.compose.resources.stringResource

/**
 * The [page] of the screenplay a beat is described on, chosen from its pages and opened beside the choice; nothing while there is
 * no page to choose, or outside a workspace.
 */
@Composable
internal fun BeatPageRow(
    page: String?,
    onSelected: (String?) -> Unit,
    modifier: Modifier = Modifier,
) {
    val screenplay = LocalMentionedIn.current ?: return
    val pages = screenplay.index.pages
    if (page == null && pages.isNullOrEmpty()) return
    val isMissing = page != null && pages != null && page !in pages
    val none = stringResource(Res.string.beat_page_none)
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(
            text = stringResource(Res.string.beat_page),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        SearchableChoiceButton(
            label = if (isMissing) missingChoiceLabel(page) else page ?: none,
            options = listOf<String?>(null) + (pages ?: listOfNotNull(page)),
            optionText = { it ?: none },
            onSelected = onSelected,
            isMissing = isMissing,
        )
        if (page != null && !isMissing) {
            IconActionButton(icon = Res.drawable.ic_page, label = stringResource(Res.string.beat_page_open), onClick = { screenplay.onPageSelected(page) })
        }
    }
}
