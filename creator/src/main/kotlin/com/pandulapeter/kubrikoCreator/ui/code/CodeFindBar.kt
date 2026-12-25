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
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.code.CodeChange
import com.pandulapeter.kubrikoCreator.code.CodeSearch
import com.pandulapeter.kubrikoCreator.ui.components.CompactTextField
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.LabeledSwitch
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_close
import kubriko.creator.generated.resources.code_find
import kubriko.creator.generated.resources.code_find_case
import kubriko.creator.generated.resources.code_find_count
import kubriko.creator.generated.resources.code_find_next
import kubriko.creator.generated.resources.code_find_none
import kubriko.creator.generated.resources.code_find_previous
import kubriko.creator.generated.resources.code_replace
import kubriko.creator.generated.resources.code_replace_all
import kubriko.creator.generated.resources.code_replace_with
import kubriko.creator.generated.resources.ic_close
import kubriko.creator.generated.resources.ic_move_down
import kubriko.creator.generated.resources.ic_move_up
import org.jetbrains.compose.resources.stringResource

/**
 * Finds and replaces in the file of [state], going to each match with Enter and back with Shift+Enter. Its buttons leave the focus
 * where it is, but for those replacing, which give it to the text, so that undoing undoes that.
 *
 * @param onReplaced Gives the focus back to the text.
 * @param onClose Closes the bar, giving the focus back to the text.
 */
@Composable
internal fun CodeFindBar(
    state: CodeEditorState,
    onReplaced: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val find = state.find
    val text = state.draft.text.toString()
    val matches = remember(text, find.query, find.isCaseSensitive) { CodeSearch.matchesOf(text, find.query, find.isCaseSensitive) }
    val selection = state.draft.selection
    val current = matches.indexOfFirst { it.isSelected(selection) }
    val focusRequester = remember { FocusRequester() }
    fun step(isBackwards: Boolean) {
        matches.nextMatch(selection, isBackwards)?.let { state.reveal(TextRange(matches[it].first, matches[it].last + 1)) }
    }
    LaunchedEffect(find.focus.isPending) {
        if (find.focus.isPending) {
            focusRequester.requestFocus()
            find.focus.consume()
        }
    }
    FlowRow(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .onPreviewKeyEvent { event ->
                (event.type == KeyEventType.KeyDown && event.key == Key.Escape).also { if (it) onClose() }
            },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
        itemVerticalAlignment = Alignment.CenterVertically,
    ) {
        CompactTextField(
            modifier = Modifier
                .width(FIELD_WIDTH)
                .focusRequester(focusRequester)
                .onPreviewKeyEvent { event ->
                    (event.type == KeyEventType.KeyDown && (event.key == Key.Enter || event.key == Key.NumPadEnter)).also { if (it) step(isBackwards = event.isShiftPressed) }
                },
            value = find.query,
            onValueChange = { find.query = it },
            placeholder = stringResource(Res.string.code_find),
            isError = find.query.isNotEmpty() && matches.isEmpty(),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                modifier = Modifier.width(COUNT_WIDTH),
                text = when {
                    find.query.isEmpty() -> ""
                    matches.isEmpty() -> stringResource(Res.string.code_find_none)
                    else -> stringResource(Res.string.code_find_count, current + 1, matches.size)
                },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            IconActionButton(icon = Res.drawable.ic_move_up, label = Res.string.code_find_previous, onClick = { step(isBackwards = true) }, isEnabled = matches.isNotEmpty(), isFocusable = false)
            IconActionButton(icon = Res.drawable.ic_move_down, label = Res.string.code_find_next, onClick = { step(isBackwards = false) }, isEnabled = matches.isNotEmpty(), isFocusable = false)
            LabeledSwitch(label = stringResource(Res.string.code_find_case), checked = find.isCaseSensitive, onCheckedChange = { find.isCaseSensitive = it })
        }
        CompactTextField(
            modifier = Modifier.width(FIELD_WIDTH),
            value = find.replacement,
            onValueChange = { find.replacement = it },
            placeholder = stringResource(Res.string.code_replace_with),
        )
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(
                modifier = Modifier.focusProperties { canFocus = false },
                enabled = matches.isNotEmpty(),
                onClick = {
                    // The first press goes to the match it would replace, so that nothing changes unseen.
                    if (current < 0) {
                        step(isBackwards = false)
                    } else {
                        state.replace(matches[current], find)
                        onReplaced()
                    }
                },
            ) { Text(stringResource(Res.string.code_replace)) }
            TextButton(
                modifier = Modifier.focusProperties { canFocus = false },
                enabled = matches.isNotEmpty(),
                onClick = {
                    val replaced = CodeSearch.replaceAll(text, matches, find.replacement)
                    state.apply(CodeChange(0, text.length, replaced, selection.min.coerceAtMost(replaced.length)))
                    onReplaced()
                },
            ) { Text(stringResource(Res.string.code_replace_all)) }
            IconActionButton(icon = Res.drawable.ic_close, label = Res.string.action_close, onClick = onClose)
        }
    }
}

/**
 * Replaces [match] and goes to the one after it.
 */
private fun CodeEditorState.replace(match: IntRange, find: CodeFindState) {
    val end = match.first + find.replacement.length
    apply(CodeChange(match.first, match.last + 1, find.replacement, end))
    val matches = find.matchesIn(draft.text.toString())
    val next = matches.indexOfFirst { it.first >= end }.takeIf { it >= 0 } ?: 0
    matches.getOrNull(next)?.let { reveal(TextRange(it.first, it.last + 1)) }
}

private val FIELD_WIDTH = 220.dp
private val COUNT_WIDTH = 72.dp
