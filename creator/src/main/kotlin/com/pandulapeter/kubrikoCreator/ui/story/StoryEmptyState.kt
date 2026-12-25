/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.story

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.AccentIcon
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_new_storyline
import kubriko.creator.generated.resources.ic_branch
import kubriko.creator.generated.resources.story_empty
import org.jetbrains.compose.resources.stringResource

/**
 * What a storyline, a beat, and a fact are, and a button starting the game's first story, for a game without one.
 */
@Composable
internal fun StoryEmptyState(modifier: Modifier = Modifier) = Box(
    modifier = modifier,
    contentAlignment = Alignment.Center,
) {
    Column(
        modifier = Modifier.verticalScroll(rememberScrollState()).padding(32.dp).widthIn(max = 440.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        AccentIcon(icon = Res.drawable.ic_branch, accent = Accent.EVENT, size = 40.dp)
        Text(
            text = stringResource(Res.string.story_empty),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        LocalStorylineCreation.current?.let { creation -> Button(onClick = creation.ask) { Text(stringResource(Res.string.action_new_storyline)) } }
    }
}
