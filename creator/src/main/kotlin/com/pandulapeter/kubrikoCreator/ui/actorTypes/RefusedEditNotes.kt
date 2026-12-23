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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.commands.AskedAndRefused
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.ui.commandTitleText
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_close
import kubriko.creator.generated.resources.block_category_custom
import kubriko.creator.generated.resources.edit_refused
import kubriko.creator.generated.resources.edit_refused_after_ai
import kubriko.creator.generated.resources.edit_refused_after_undo
import kubriko.creator.generated.resources.edit_refused_gone
import kubriko.creator.generated.resources.edit_refused_typed
import kubriko.creator.generated.resources.ic_close
import org.jetbrains.compose.resources.stringResource

/**
 * What was asked for in [area] and wasn't made after all, each saying what it was, why, and what was typed for it, which can be
 * copied, until it is closed. Screen readers say each as it appears.
 */
@Composable
internal fun RefusedEditNotes(edits: RefusedEdits, area: EditorArea, modifier: Modifier = Modifier) = Column(
    modifier = modifier,
) {
    edits.of(area).forEach { edit ->
        key(edit) {
            EditorNote(
                trailing = {
                    IconActionButton(
                        icon = Res.drawable.ic_close,
                        label = Res.string.action_close,
                        onClick = { edits.dismiss(edit) },
                        isSmall = true,
                    )
                },
            ) {
                val typeName = if (edit.typeName == ProjectCustomBlocks.TYPE_NAME) stringResource(Res.string.block_category_custom) else edit.typeName
                Text(
                    text = stringResource(Res.string.edit_refused, commandTitleText(edit.refused.commandName), typeName, edit.refused.reasonText()),
                    style = MaterialTheme.typography.bodySmall,
                )
                if (edit.typed != null) {
                    SelectionContainer {
                        Text(
                            text = stringResource(Res.string.edit_refused_typed, edit.typed),
                            style = MaterialTheme.typography.bodySmall,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AskedAndRefused.reasonText(): String {
    if (rejection.reason != CommandProblem.CHANGED_MEANWHILE) return rejection.toFieldError().let { stringResource(it.text, *it.arguments.toTypedArray()) }
    val change = changedBy ?: return stringResource(Res.string.edit_refused_gone)
    return stringResource(if (change.step != null) Res.string.edit_refused_after_undo else Res.string.edit_refused_after_ai)
}
