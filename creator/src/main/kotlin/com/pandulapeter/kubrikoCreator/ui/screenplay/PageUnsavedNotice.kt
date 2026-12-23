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
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_dont_save
import kubriko.creator.generated.resources.action_put_page_back
import kubriko.creator.generated.resources.action_try_again
import kubriko.creator.generated.resources.page_gone_note
import kubriko.creator.generated.resources.page_gone_title
import kubriko.creator.generated.resources.page_unsaved_note
import kubriko.creator.generated.resources.page_unsaved_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * Tells, above the page, that something typed isn't saved: saving it failed, or the page's file [isGone]. Its buttons leave
 * the focus in the chunk being typed into, since leaving that ends the typing.
 */
@Composable
internal fun PageUnsavedNotice(
    isGone: Boolean,
    onTryAgain: () -> Unit,
    onPutBack: () -> Unit,
    onDiscard: () -> Unit,
) = Row(
    modifier = Modifier
        .fillMaxWidth()
        .background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(6.dp))
        .padding(horizontal = 12.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    Column(modifier = Modifier.weight(1f)) {
        Text(
            text = stringResource(if (isGone) Res.string.page_gone_title else Res.string.page_unsaved_title),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
        Text(
            text = stringResource(if (isGone) Res.string.page_gone_note else Res.string.page_unsaved_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSecondaryContainer,
        )
    }
    if (isGone) {
        NoticeButton(Res.string.action_put_page_back, onPutBack)
        NoticeButton(Res.string.action_dont_save, onDiscard)
    } else {
        NoticeButton(Res.string.action_try_again, onTryAgain)
    }
}

@Composable
private fun NoticeButton(label: StringResource, onClick: () -> Unit) = TextButton(
    modifier = Modifier.focusProperties { canFocus = false },
    onClick = onClick,
) {
    Text(stringResource(label))
}
