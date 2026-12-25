/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.code

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.code_caret
import kubriko.creator.generated.resources.code_next_problem
import kubriko.creator.generated.resources.ic_move_down
import org.jetbrains.compose.resources.stringResource

/**
 * Where the caret is in the file of [state], and what the last build found wrong there, or, with nothing at the caret's line,
 * first after it, which [IconActionButton] goes to.
 */
@Composable
internal fun CodeStatusBar(state: CodeEditorState, problems: Map<Int, List<ConsoleEntry.Problem>>) = Row(
    modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 2.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val text = state.draft.text
    val caret = state.draft.selection.end.coerceAtMost(text.length)
    val line = text.subSequence(0, caret).count { it == '\n' } + 1
    val column = caret - (if (caret == 0) -1 else text.lastIndexOf('\n', caret - 1))
    val problemLine = line.takeIf { it in problems } ?: problems.keys.filter { it > line }.minOrNull() ?: problems.keys.minOrNull()
    val problem = problems[problemLine]?.first()
    Text(
        modifier = Modifier.weight(1f),
        text = problem?.message.orEmpty(),
        style = MaterialTheme.typography.bodySmall,
        color = if (problemLine == line) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
    )
    if (problem != null) {
        val next = problems.keys.filter { it > line }.minOrNull() ?: problems.keys.min()
        IconActionButton(icon = Res.drawable.ic_move_down, label = Res.string.code_next_problem, onClick = { state.goTo(next, problems.getValue(next).first().column ?: 1) }, isFocusable = false)
    }
    Text(text = stringResource(Res.string.code_caret, line, column), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
}
