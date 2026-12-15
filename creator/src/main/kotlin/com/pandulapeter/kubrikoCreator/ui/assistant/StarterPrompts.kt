/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.assistant

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.components.LocalIsAiEnabled
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.assistant_starter_explain
import kubriko.creator.generated.resources.assistant_starter_next
import kubriko.creator.generated.resources.assistant_starter_player
import kubriko.creator.generated.resources.assistant_starter_score
import org.jetbrains.compose.resources.stringResource

/**
 * Examples of what to ask in a conversation with nothing in it yet: a click writes one into the conversation's [draft],
 * for the user to read, change, and send. They are left out while the draft holds anything else, which a click would
 * otherwise replace.
 *
 * @param onWritten Called once the draft holds the example, to put the focus where it can be changed and sent.
 */
@Composable
internal fun StarterPrompts(
    draft: TextFieldState,
    onWritten: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val prompts = STARTERS.map { stringResource(it) }
    val isShown by remember(draft, prompts) { derivedStateOf { draft.text.isBlank() || draft.text.toString() in prompts } }
    if (!isShown || !LocalIsAiEnabled.current) return
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        prompts.forEach { prompt ->
            StarterPrompt(
                text = prompt,
                onClick = {
                    draft.setTextAndPlaceCursorAtEnd(prompt)
                    onWritten()
                },
            )
        }
    }
}

@Composable
private fun StarterPrompt(
    text: String,
    onClick: () -> Unit,
) = Surface(
    modifier = Modifier.fillMaxWidth(),
    onClick = onClick,
    shape = MaterialTheme.shapes.small,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
) {
    Text(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
        text = text,
        style = MaterialTheme.typography.bodyMedium,
    )
}

private val STARTERS = listOf(
    Res.string.assistant_starter_player,
    Res.string.assistant_starter_score,
    Res.string.assistant_starter_explain,
    Res.string.assistant_starter_next,
)
