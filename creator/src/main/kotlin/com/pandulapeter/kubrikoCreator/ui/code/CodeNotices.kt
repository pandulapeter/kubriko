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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.template.LineDiff
import com.pandulapeter.kubrikoCreator.ui.DiffLines
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_dont_save
import kubriko.creator.generated.resources.action_keep_mine
import kubriko.creator.generated.resources.action_load_change
import kubriko.creator.generated.resources.action_put_page_back
import kubriko.creator.generated.resources.action_try_again
import kubriko.creator.generated.resources.code_conflict_note
import kubriko.creator.generated.resources.code_conflict_title
import kubriko.creator.generated.resources.code_uneditable_note
import kubriko.creator.generated.resources.code_unsaved_note
import kubriko.creator.generated.resources.page_gone_note
import kubriko.creator.generated.resources.page_gone_title
import kubriko.creator.generated.resources.page_unsaved_title
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What keeps the text of [state] from being saved, with what can be done about it: the file was changed elsewhere, which shows
 * what choosing that would change, it is gone or no longer text, or saving it failed. Its buttons leave the focus in the text.
 *
 * @param onDiscard Gives up what is typed into a file that is gone or can't be edited.
 */
@Composable
internal fun CodeNotices(state: CodeEditorState, onDiscard: () -> Unit) {
    val theirs = state.theirs
    when {
        theirs != null -> CodeNotice(
            title = Res.string.code_conflict_title,
            note = Res.string.code_conflict_note,
            actions = listOf(Res.string.action_keep_mine to { state.keepMine() }, Res.string.action_load_change to state::loadTheirs),
        ) {
            val mine = state.draft.text.toString()
            val lines = remember(mine, theirs) { if (LineDiff.isSmallEnough(mine, theirs)) LineDiff.withContext(LineDiff.of(mine, theirs)) else null }
            if (lines != null) DiffLines(modifier = Modifier.heightIn(max = 200.dp).verticalScroll(rememberScrollState()), lines = lines)
        }
        state.isUneditable && state.hasUnsavedText -> CodeNotice(
            title = Res.string.page_unsaved_title,
            note = Res.string.code_uneditable_note,
            actions = listOf(Res.string.action_dont_save to onDiscard),
        )
        state.isGone && state.hasUnsavedText -> CodeNotice(
            title = Res.string.page_gone_title,
            note = Res.string.page_gone_note,
            actions = listOf(Res.string.action_put_page_back to { state.putBack() }, Res.string.action_dont_save to onDiscard),
        )
        state.isSaveFailed && state.hasUnsavedText -> CodeNotice(
            title = Res.string.page_unsaved_title,
            note = Res.string.code_unsaved_note,
            actions = listOf(Res.string.action_try_again to { state.save() }),
        )
    }
}

@Composable
private fun CodeNotice(
    title: StringResource,
    note: StringResource,
    actions: List<Pair<StringResource, () -> Unit>>,
    content: @Composable () -> Unit = {},
) = Column(
    modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.secondaryContainer).padding(horizontal = 12.dp, vertical = 8.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = stringResource(title), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSecondaryContainer)
            Text(text = stringResource(note), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSecondaryContainer)
        }
        actions.forEach { (label, onClick) ->
            TextButton(modifier = Modifier.focusProperties { canFocus = false }, onClick = onClick) { Text(stringResource(label)) }
        }
    }
    content()
}
