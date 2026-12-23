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
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.commands.AskedAndRefused
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.ui.LocalTextClipboard
import com.pandulapeter.kubrikoCreator.ui.commandTitleText
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_copy
import kubriko.creator.generated.resources.block_category_custom
import kubriko.creator.generated.resources.edit_refused
import kubriko.creator.generated.resources.edit_refused_after_ai
import kubriko.creator.generated.resources.edit_refused_after_undo
import kubriko.creator.generated.resources.edit_refused_beside
import kubriko.creator.generated.resources.edit_refused_beside_after_ai
import kubriko.creator.generated.resources.edit_refused_beside_after_undo
import kubriko.creator.generated.resources.edit_refused_gone
import kubriko.creator.generated.resources.edit_refused_show_all
import kubriko.creator.generated.resources.edit_refused_show_less
import kubriko.creator.generated.resources.edit_refused_to
import kubriko.creator.generated.resources.edit_refused_typed
import kubriko.creator.generated.resources.ic_chevron
import kubriko.creator.generated.resources.ic_copy
import org.jetbrains.compose.resources.stringResource

/**
 * Each of [edits], which were asked for of the type now called [typeName] and not made after all: what it was, why, and what was typed for it. One nothing was typed
 * for goes after a while, since there is nothing to copy from it.
 */
@Composable
internal fun RefusedEditNotes(edits: List<RefusedEdit>, typeName: String, onDismiss: (RefusedEdit) -> Unit) = edits.forEach { edit ->
    key(edit.subject) {
        EditorNote(
            message = edit.text(typeName),
            identity = edit,
            onClose = { onDismiss(edit) },
            isKept = edit.typed != null,
        ) {
            if (edit.typed != null) TypedText(edit.typed)
        }
    }
}

@Composable
private fun RefusedEdit.text(typeName: String): String {
    val command = commandTitleText(refused.commandName)
    val place = if (typeName == ProjectCustomBlocks.TYPE_NAME) stringResource(Res.string.block_category_custom) else typeName
    val name = when (thing) {
        is EditedThing.Named -> thing.name.let { if (it.length > MAXIMUM_NAME_LENGTH) it.take(MAXIMUM_NAME_LENGTH) + "\u2026" else it }
        is EditedThing.Titled -> stringResource(thing.title)
        null -> return stringResource(Res.string.edit_refused, command, place, refused.reasonText())
    }
    return stringResource(Res.string.edit_refused_to, command, name, place, refused.reasonText())
}

/**
 * The [typed] text, its first lines only until all of it is asked for, and a button that copies all of it either way.
 */
@Composable
private fun TypedText(typed: String) {
    var isExpanded by remember { mutableStateOf(false) }
    var isCut by remember { mutableStateOf(false) }
    val clipboard = LocalTextClipboard.current
    Row(
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SelectionContainer(modifier = Modifier.weight(1f)) {
            Text(
                text = stringResource(Res.string.edit_refused_typed, typed),
                style = MaterialTheme.typography.bodySmall,
                maxLines = if (isExpanded) Int.MAX_VALUE else COLLAPSED_LINE_COUNT,
                overflow = TextOverflow.Ellipsis,
                onTextLayout = { if (!isExpanded) isCut = it.hasVisualOverflow },
            )
        }
        if (isCut) {
            IconActionButton(
                modifier = Modifier.rotate(if (isExpanded) 180f else 0f),
                icon = Res.drawable.ic_chevron,
                label = if (isExpanded) Res.string.edit_refused_show_less else Res.string.edit_refused_show_all,
                onClick = { isExpanded = !isExpanded },
                isSmall = true,
            )
        }
        IconActionButton(
            icon = Res.drawable.ic_copy,
            label = Res.string.action_copy,
            onClick = { clipboard.copy(typed) },
            isSmall = true,
        )
    }
}

@Composable
private fun AskedAndRefused.reasonText(): String {
    val isByUndo = changedBy?.step != null
    return when (rejection.reason) {
        CommandProblem.CHANGED_MEANWHILE -> when {
            changedBy == null -> stringResource(Res.string.edit_refused_gone)
            isByUndo -> stringResource(Res.string.edit_refused_after_undo)
            else -> stringResource(Res.string.edit_refused_after_ai)
        }
        CommandProblem.CHANGED_BESIDE -> when {
            changedBy == null -> stringResource(Res.string.edit_refused_beside)
            isByUndo -> stringResource(Res.string.edit_refused_beside_after_undo)
            else -> stringResource(Res.string.edit_refused_beside_after_ai)
        }
        else -> rejection.toFieldError().let { stringResource(it.text, *it.arguments.toTypedArray()) }
    }
}

private const val COLLAPSED_LINE_COUNT = 3
private const val MAXIMUM_NAME_LENGTH = 40
