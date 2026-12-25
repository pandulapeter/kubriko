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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.myBlocks.AddToMyBlocks
import com.pandulapeter.kubrikoCreator.commands.myBlocks.MyBlockStatus
import com.pandulapeter.kubrikoCreator.commands.myBlocks.UpdateFromMyBlocks
import com.pandulapeter.kubrikoCreator.ui.components.FieldErrorText
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_add_as_new_my_block
import kubriko.creator.generated.resources.action_add_to_my_blocks
import kubriko.creator.generated.resources.action_see_newer_my_block
import kubriko.creator.generated.resources.action_update_my_blocks
import kubriko.creator.generated.resources.my_block_status_both_changed
import kubriko.creator.generated.resources.my_block_status_changed_here
import kubriko.creator.generated.resources.my_block_status_newer
import kubriko.creator.generated.resources.my_block_status_same
import kubriko.creator.generated.resources.my_blocks_replace_confirm
import kubriko.creator.generated.resources.my_blocks_replace_message
import kubriko.creator.generated.resources.my_blocks_replace_title
import kubriko.creator.generated.resources.my_blocks_update_confirm
import kubriko.creator.generated.resources.my_blocks_update_message
import kubriko.creator.generated.resources.my_blocks_update_title
import org.jetbrains.compose.resources.stringResource

/**
 * Whether the shared custom Block [event] is one of the user's own Blocks too, and what can be done about it: adding it, or, where the two
 * differ, seeing how before one takes the place of the other. [projectBlocks] are all the shared ones.
 */
@Composable
internal fun MyBlockSection(event: EventDefinition, projectBlocks: List<EventDefinition>) {
    val access = LocalMyBlocks.current ?: return
    val name = event.name ?: return
    val status = remember(access, projectBlocks, name) { access.statusOf(name) } ?: return
    var refused by remember(access, projectBlocks, name) { mutableStateOf<Rejection?>(null) }
    var replacing by remember(name) { mutableStateOf<AddToMyBlocks.Preview?>(null) }
    var comparedWith by remember(name) { mutableStateOf<MyBlockStatus?>(null) }
    fun add() {
        val adding = access.addingOf(name)
        when {
            adding.rejection != null -> refused = adding.rejection
            adding.replaced.isNotEmpty() -> replacing = adding
            else -> refused = access.change(Invocation(AddToMyBlocks, AddToMyBlocks.Input(name)))
        }
    }
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp)) {
        MyBlockStatusRow(status, onAdd = ::add, onAddAsNew = { refused = access.change(Invocation(AddToMyBlocks, AddToMyBlocks.Input(name, isNew = true))) }, onSeeNewer = { comparedWith = status })
        refused?.let { FieldErrorText(it.toFieldError()) }
    }
    replacing?.let { adding ->
        val changes = adding.replaced.mapNotNull { before -> adding.added.firstOrNull { it.name == before.name }?.let { MyBlockChange(before, it) } }
        MyBlockComparisonDialog(
            title = stringResource(Res.string.my_blocks_replace_title),
            message = stringResource(Res.string.my_blocks_replace_message),
            confirmLabel = stringResource(Res.string.my_blocks_replace_confirm),
            changes = changes,
            library = access.library,
            onConfirm = { access.change(Invocation(AddToMyBlocks, AddToMyBlocks.Input(name, replacing = adding.agreed))) },
            onDismiss = { replacing = null },
        )
    }
    // What was shown stays what is agreed to, whatever changes behind the dialog.
    comparedWith?.let { shown ->
        val there = shown.there ?: return@let
        val comparedTo = shown.here
        MyBlockComparisonDialog(
            title = stringResource(Res.string.my_blocks_update_title),
            message = stringResource(Res.string.my_blocks_update_message),
            confirmLabel = stringResource(Res.string.my_blocks_update_confirm),
            changes = listOf(MyBlockChange(comparedTo, there)),
            library = access.library,
            onConfirm = { access.change(Invocation(UpdateFromMyBlocks, UpdateFromMyBlocks.Input(name, there.version, comparedTo.version))) },
            onDismiss = { comparedWith = null },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MyBlockStatusRow(status: MyBlockStatus, onAdd: () -> Unit, onAddAsNew: () -> Unit, onSeeNewer: () -> Unit) = FlowRow(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    itemVerticalAlignment = Alignment.CenterVertically,
) {
    val text = when {
        status.there == null -> null
        status.isChangedHere && status.isChangedThere -> Res.string.my_block_status_both_changed
        status.isChangedHere -> Res.string.my_block_status_changed_here
        status.isChangedThere -> Res.string.my_block_status_newer
        else -> Res.string.my_block_status_same
    }
    if (text != null) Text(text = stringResource(text), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (status.isChangedThere) TextButton(onClick = onSeeNewer) { Text(stringResource(Res.string.action_see_newer_my_block)) }
    if (status.there == null || status.isChangedHere) {
        TextButton(onClick = onAdd) { Text(stringResource(if (status.there == null) Res.string.action_add_to_my_blocks else Res.string.action_update_my_blocks)) }
    }
    if (status.isChangedHere) TextButton(onClick = onAddAsNew) { Text(stringResource(Res.string.action_add_as_new_my_block)) }
}
