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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.agentclientprotocol.model.PermissionOption
import com.agentclientprotocol.model.PermissionOptionKind
import com.agentclientprotocol.model.ToolKind
import com.pandulapeter.kubrikoCreator.ai.assistant.PermissionRequest
import com.pandulapeter.kubrikoCreator.template.ProposedFileChange
import com.pandulapeter.kubrikoCreator.ui.FileDiff
import com.pandulapeter.kubrikoCreator.ui.components.scrollEdgeFades
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.assistant_permission_delete
import kubriko.creator.generated.resources.assistant_permission_edit
import kubriko.creator.generated.resources.assistant_permission_execute
import kubriko.creator.generated.resources.assistant_permission_fetch
import kubriko.creator.generated.resources.assistant_permission_input_more
import kubriko.creator.generated.resources.assistant_permission_move
import kubriko.creator.generated.resources.assistant_permission_other
import kubriko.creator.generated.resources.assistant_permission_outside
import kubriko.creator.generated.resources.assistant_permission_read
import kubriko.creator.generated.resources.assistant_permission_search
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource
import kotlin.math.roundToInt

/**
 * The agent asking to run a tool call, with the answers it offers (allow once, always, or reject), as the agent names them.
 * A change the agent would make with its own tools says that Undo can't revert it, and shows the diffs the agent sent.
 *
 * What is asked about may be a script of any length, so it scrolls between the sentence and the answers, which always
 * stay in sight, and the card leaves part of a short panel to what is under it.
 */
@Composable
internal fun PermissionCard(
    request: PermissionRequest,
    onAnswer: (PermissionOption) -> Unit,
    modifier: Modifier = Modifier,
) = AssistantCard(modifier.takingAtMost(PANEL_SHARE)) {
    Text(
        text = stringResource(request.toolCall.kind.question()),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSecondaryContainer,
    )
    RequestedCall(
        modifier = Modifier.weight(1f, fill = false),
        request = request,
    )
    if (request.isOutsideCreator) {
        Text(
            text = stringResource(Res.string.assistant_permission_outside),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.error,
        )
    }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        request.options.forEach { option ->
            if (option.kind == PermissionOptionKind.ALLOW_ONCE || option.kind == PermissionOptionKind.ALLOW_ALWAYS) {
                FilledTonalButton(onClick = { onAnswer(option) }) { Text(option.name) }
            } else {
                OutlinedButton(onClick = { onAnswer(option) }) { Text(option.name) }
            }
        }
    }
}

/**
 * The call as the agent names it, a command in full, the files and the input it goes with, and the changes to files it
 * would make.
 */
@Composable
private fun RequestedCall(
    request: PermissionRequest,
    modifier: Modifier,
) {
    val scroll = rememberScrollState()
    val input = remember(request) { request.input }
    val otherPaths = remember(request) { request.otherPaths }
    Column(
        modifier = modifier
            .heightIn(max = MAXIMUM_CALL_HEIGHT)
            .scrollEdgeFades(scroll, MaterialTheme.colorScheme.secondaryContainer)
            .verticalScroll(scroll),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        SelectionContainer {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CallText(request.toolCall.title ?: request.toolCall.toolCallId.value)
                if (otherPaths.isNotEmpty()) CallText(otherPaths.joinToString("\n"))
                if (input.isNotEmpty()) CallText(input.take(MAXIMUM_INPUT_LENGTH))
            }
        }
        val hiddenLength = input.length - MAXIMUM_INPUT_LENGTH
        if (hiddenLength > 0) {
            Text(
                text = pluralStringResource(Res.plurals.assistant_permission_input_more, hiddenLength, hiddenLength),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
        request.diffs.forEach { diff ->
            FileDiff(ProposedFileChange(path = diff.path, before = diff.oldText.orEmpty(), after = diff.newText, isNew = diff.oldText == null))
        }
    }
}

@Composable
private fun CallText(text: String) = Text(
    text = text,
    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
    color = MaterialTheme.colorScheme.onSecondaryContainer,
)

private fun ToolKind?.question() = when (this) {
    ToolKind.EXECUTE -> Res.string.assistant_permission_execute
    ToolKind.EDIT -> Res.string.assistant_permission_edit
    ToolKind.DELETE -> Res.string.assistant_permission_delete
    ToolKind.MOVE -> Res.string.assistant_permission_move
    ToolKind.READ -> Res.string.assistant_permission_read
    ToolKind.SEARCH -> Res.string.assistant_permission_search
    ToolKind.FETCH -> Res.string.assistant_permission_fetch
    else -> Res.string.assistant_permission_other
}

/**
 * Keeps this at most [share] of the height it is offered, where that is bounded.
 */
private fun Modifier.takingAtMost(share: Float) = layout { measurable, constraints ->
    val height = if (constraints.hasBoundedHeight) (constraints.maxHeight * share).roundToInt().coerceAtLeast(constraints.minHeight) else constraints.maxHeight
    val placeable = measurable.measure(constraints.copy(maxHeight = height))
    layout(placeable.width, placeable.height) { placeable.place(0, 0) }
}

private const val PANEL_SHARE = 0.7f

/**
 * How much of a call's input is laid out: more than anyone reads, without holding up the panel.
 */
internal const val MAXIMUM_INPUT_LENGTH = 20_000
private val MAXIMUM_CALL_HEIGHT = 240.dp
