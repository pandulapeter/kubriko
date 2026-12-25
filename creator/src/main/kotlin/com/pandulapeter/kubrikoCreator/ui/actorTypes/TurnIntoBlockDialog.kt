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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.CustomBlockNaming
import com.pandulapeter.kubrikoCreator.actors.CustomBlockSignature
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.PropertyNaming
import com.pandulapeter.kubrikoCreator.actors.RunValue
import com.pandulapeter.kubrikoCreator.actors.runValues
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.TurnIntoBlock
import com.pandulapeter.kubrikoCreator.ui.components.CompactTextField
import com.pandulapeter.kubrikoCreator.ui.components.CreatorDialog
import com.pandulapeter.kubrikoCreator.ui.components.FieldErrorText
import com.pandulapeter.kubrikoCreator.ui.components.LabeledSwitch
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import com.pandulapeter.kubrikoCreator.ui.text
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_cancel
import kubriko.creator.generated.resources.project_custom_blocks
import kubriko.creator.generated.resources.turn_into_block_call
import kubriko.creator.generated.resources.turn_into_block_confirm
import kubriko.creator.generated.resources.turn_into_block_elsewhere
import kubriko.creator.generated.resources.turn_into_block_message
import kubriko.creator.generated.resources.turn_into_block_name
import kubriko.creator.generated.resources.turn_into_block_owner
import kubriko.creator.generated.resources.turn_into_block_title
import kubriko.creator.generated.resources.turn_into_block_values
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What [TurnIntoBlockDialog] asks: what the custom Block is called and which type it is one of, the names of the parameters taken
 * instead of the Blocks' values, by [RunValue.index], and whether the same Blocks are replaced elsewhere too.
 */
internal data class TurnedBlock(
    val name: String,
    val owner: String,
    val parameters: Map<Int, String> = emptyMap(),
    val replacesElsewhere: Boolean = false,
)

/**
 * Asks how [blocks], each with its own scope of [scopes], become a custom Block of one of [owners].
 *
 * @param previewOf What would come of it as it is asked now.
 * @param onTurn Does it, or returns why it can't be done.
 */
@Composable
internal fun TurnIntoBlockDialog(
    blocks: List<BlockDefinition>,
    scopes: List<BlockScope>,
    owners: List<String>,
    previewOf: (TurnedBlock) -> TurnIntoBlock.Preview,
    onTurn: (TurnedBlock) -> Rejection?,
    onDismiss: () -> Unit,
) {
    val scope = scopes.first()
    val values = remember(blocks) { blocks.runValues() }
    var asked by remember { mutableStateOf(TurnedBlock(CustomBlockNaming.freeName(CustomBlockNaming.DEFAULT_NAME, scope.customBlocks.map { it.name }), owners.firstOrNull() ?: scope.typeName)) }
    var refused by remember { mutableStateOf<Rejection?>(null) }
    val preview = remember(asked, blocks, scopes) { previewOf(asked) }
    fun ask(changed: TurnedBlock) {
        asked = changed
        refused = null
    }
    CreatorDialog(
        title = stringResource(Res.string.turn_into_block_title),
        maxWidth = 560.dp,
        onDismiss = onDismiss,
        confirmButton = {
            TextButton(
                enabled = preview.rejection == null,
                onClick = { refused = onTurn(asked).also { if (it == null) onDismiss() } },
            ) { Text(stringResource(Res.string.turn_into_block_confirm)) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(Res.string.action_cancel)) } },
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(text = stringResource(Res.string.turn_into_block_message), style = MaterialTheme.typography.bodyMedium)
            CompactTextField(
                modifier = Modifier.fillMaxWidth(),
                value = asked.name,
                onValueChange = { ask(asked.copy(name = it)) },
                label = stringResource(Res.string.turn_into_block_name),
            )
            preview.customBlock?.let { customBlock -> preview.call?.let { CallPreview(it, customBlock, scope) } }
            if (owners.size > 1) OwnerRow(asked.owner, owners, onSelected = { ask(asked.copy(owner = it)) })
            if (values.isNotEmpty()) {
                Text(text = stringResource(Res.string.turn_into_block_values), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Column(modifier = Modifier.heightIn(max = 260.dp).verticalScroll(rememberScrollState())) {
                    values.forEach { value ->
                        key(value.index) {
                            ValueRow(
                                value = value,
                                block = blocks[value.blockIndex],
                                scope = scopes[value.blockIndex],
                                parameter = asked.parameters[value.index],
                                newName = { freeParameterName(value, asked, scope) },
                                onParameterChange = { name -> ask(asked.copy(parameters = if (name == null) asked.parameters - value.index else asked.parameters + (value.index to name))) },
                            )
                        }
                    }
                }
            }
            if (preview.elsewhereCount > 0) {
                LabeledSwitch(
                    modifier = Modifier.fillMaxWidth(),
                    label = pluralStringResource(Res.plurals.turn_into_block_elsewhere, preview.elsewhereCount, preview.elsewhereCount),
                    checked = asked.replacesElsewhere,
                    onCheckedChange = { ask(asked.copy(replacesElsewhere = it)) },
                )
            }
            (refused ?: preview.rejection)?.let { FieldErrorText(it.toFieldError()) }
        }
    }
}

/**
 * How [call] will read where the Blocks were, whose [scope] doesn't know [customBlock] yet.
 */
@Composable
private fun CallPreview(call: BlockDefinition.CallBlock, customBlock: CustomBlockSignature, scope: BlockScope) = Column(
    verticalArrangement = Arrangement.spacedBy(2.dp),
) {
    val writer = rememberSentenceWriter(remember(scope, customBlock) { scope.copy(customBlocks = scope.customBlocks.filter { it.name != customBlock.name } + customBlock) })
    Text(text = stringResource(Res.string.turn_into_block_call), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    Text(text = writer.sentenceOf(call).text(), style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun OwnerRow(owner: String, owners: List<String>, onSelected: (String) -> Unit) = Row(
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val shared = stringResource(Res.string.project_custom_blocks)
    fun textOf(name: String) = if (name == ProjectCustomBlocks.TYPE_NAME) shared else name
    Text(text = stringResource(Res.string.turn_into_block_owner), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    SearchableChoiceButton(
        label = textOf(owner),
        options = owners,
        optionText = { textOf(it) },
        onSelected = onSelected,
    )
}

/**
 * One [value] of [block], which the custom Block takes as [parameter] unless that is null.
 */
@Composable
private fun ValueRow(
    value: RunValue,
    block: BlockDefinition,
    scope: BlockScope,
    parameter: String?,
    newName: () -> String,
    onParameterChange: (String?) -> Unit,
) = Row(
    modifier = Modifier.fillMaxWidth().heightIn(min = 32.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val writer = rememberSentenceWriter(scope)
    Row(
        modifier = Modifier
            .weight(1f)
            .toggleable(value = parameter != null, role = Role.Checkbox, onValueChange = { onParameterChange(if (it) newName() else null) })
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Checkbox(checked = parameter != null, onCheckedChange = null)
        Text(text = writer.phraseOf(value.value).text(), style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            modifier = Modifier.weight(1f),
            text = writer.sentenceOf(block).text(),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    if (parameter != null) {
        CompactTextField(
            modifier = Modifier.width(160.dp),
            value = parameter,
            onValueChange = onParameterChange,
        )
    }
}

/**
 * What a parameter taken instead of [value] is called until the user says otherwise: something neither a Property nor another
 * parameter of [asked] is.
 */
private fun freeParameterName(value: RunValue, asked: TurnedBlock, scope: BlockScope) = PropertyNaming.freeName(
    base = when (value.value) {
        is BlockArgument.Number -> "amount"
        is BlockArgument.Text -> "words"
        is BlockArgument.Toggle -> "isOn"
        is BlockArgument.Color -> "tint"
        is BlockArgument.ActorType -> "kind"
        is BlockArgument.Sound -> "sound"
        is BlockArgument.Music -> "music"
        is BlockArgument.Scene -> "scene"
        is BlockArgument.Key -> "key"
        is BlockArgument.Actor, is BlockArgument.Place -> "value"
    },
    existingNames = scope.properties.map { it.name } + asked.parameters.values,
    kind = scope.kind,
)
