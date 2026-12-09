/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.customEvents

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventNaming
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.PropertyNaming
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.customEvents.AddCustomEventParameter
import com.pandulapeter.kubrikoCreator.commands.customEvents.DeleteCustomEvent
import com.pandulapeter.kubrikoCreator.commands.customEvents.EditCustomEventParameter
import com.pandulapeter.kubrikoCreator.commands.customEvents.RemoveCustomEventParameter
import com.pandulapeter.kubrikoCreator.commands.customEvents.RenameCustomEvent
import com.pandulapeter.kubrikoCreator.commands.customEvents.SetCustomEventDetails
import com.pandulapeter.kubrikoCreator.ui.HealthFindingPlace
import com.pandulapeter.kubrikoCreator.ui.HealthHintsList
import com.pandulapeter.kubrikoCreator.ui.actorTypes.CommittedNameField
import com.pandulapeter.kubrikoCreator.ui.actorTypes.ListItemKeys
import com.pandulapeter.kubrikoCreator.ui.actorTypes.NamedValueRow
import com.pandulapeter.kubrikoCreator.ui.actorTypes.icon
import com.pandulapeter.kubrikoCreator.ui.actorTypes.title
import com.pandulapeter.kubrikoCreator.ui.components.BufferedTextField
import com.pandulapeter.kubrikoCreator.ui.components.FieldErrorText
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.LabeledSwitch
import com.pandulapeter.kubrikoCreator.ui.components.MenuIconButton
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_add_parameter
import kubriko.creator.generated.resources.action_delete_custom_event
import kubriko.creator.generated.resources.custom_block_parameters
import kubriko.creator.generated.resources.custom_event_description
import kubriko.creator.generated.resources.custom_event_has_sender
import kubriko.creator.generated.resources.custom_event_name
import kubriko.creator.generated.resources.custom_event_parameters_none
import kubriko.creator.generated.resources.custom_event_received_by
import kubriko.creator.generated.resources.custom_event_received_by_none
import kubriko.creator.generated.resources.custom_event_sent_by
import kubriko.creator.generated.resources.custom_event_sent_by_none
import kubriko.creator.generated.resources.ic_add
import kubriko.creator.generated.resources.ic_delete
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What [customEvent] is: its name (renamed with every Send and receiver once it is typed), what it means, whether it tells
 * who sent it, its parameters, each with the value a Send that gives it nothing gives it, and who sends and receives it.
 *
 * @param otherNames The names it can't take: every type's and every other custom Event's.
 * @param onRenamed Told its new name once a rename is applied, so it stays the one shown.
 */
@Composable
internal fun CustomEventDetails(
    customEvent: CustomEventDefinition,
    otherNames: List<String>,
    use: CustomEventUse,
    onCommand: (Invocation<*>, onSuccess: () -> Unit) -> Unit,
    onCommandIfValid: (Invocation<*>) -> Rejection?,
    onRenamed: (String) -> Unit,
    modifier: Modifier = Modifier,
) = Column(
    modifier = modifier.padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    val name = customEvent.name
    var renameRejection by remember(name) { mutableStateOf<Rejection?>(null) }
    var senderRejection by remember(name) { mutableStateOf<Rejection?>(null) }
    Row(verticalAlignment = Alignment.CenterVertically) {
        CommittedNameField(
            modifier = Modifier.weight(1f),
            name = name,
            label = Res.string.custom_event_name,
            isValid = { CustomEventNaming.validate(it, otherNames) == null },
            onRename = { newName -> onCommandIfValid(Invocation(RenameCustomEvent, RenameCustomEvent.Input(name, newName))).also { if (it == null) onRenamed(newName) } },
            rejection = renameRejection,
            onRejectionChange = { renameRejection = it },
        )
        IconActionButton(
            icon = Res.drawable.ic_delete,
            label = Res.string.action_delete_custom_event,
            onClick = { onCommand(Invocation(DeleteCustomEvent, DeleteCustomEvent.Input(name))) {} },
        )
    }
    renameRejection?.let { FieldErrorText(it.toFieldError()) }
    HealthHintsList(HealthFindingPlace.CustomEvent(name))
    BufferedTextField(
        modifier = Modifier.fillMaxWidth(),
        value = customEvent.description.orEmpty(),
        onValueChange = { onCommand(Invocation(SetCustomEventDetails, SetCustomEventDetails.Input(name, description = it))) {} },
        label = stringResource(Res.string.custom_event_description),
    )
    LabeledSwitch(
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(Res.string.custom_event_has_sender),
        checked = customEvent.hasSender,
        onCheckedChange = { senderRejection = onCommandIfValid(Invocation(SetCustomEventDetails, SetCustomEventDetails.Input(name, hasSender = it))) },
    )
    senderRejection?.let { FieldErrorText(it.toFieldError()) }
    Parameters(customEvent, onCommand, onCommandIfValid)
    UseLine(Res.string.custom_event_sent_by, Res.string.custom_event_sent_by_none, use.senders)
    UseLine(Res.string.custom_event_received_by, Res.string.custom_event_received_by_none, use.receivers)
}

@Composable
private fun Parameters(
    customEvent: CustomEventDefinition,
    onCommand: (Invocation<*>, onSuccess: () -> Unit) -> Unit,
    onCommandIfValid: (Invocation<*>) -> Rejection?,
) {
    val name = customEvent.name
    var addRejection by remember(name) { mutableStateOf<Rejection?>(null) }
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(modifier = Modifier.weight(1f), text = stringResource(Res.string.custom_block_parameters), style = MaterialTheme.typography.labelLarge)
        MenuIconButton(
            icon = Res.drawable.ic_add,
            label = Res.string.action_add_parameter,
            options = BlockArgument.PARAMETER_KINDS,
            optionText = { stringResource(it.title) },
            optionIcon = { it.icon },
            onSelected = { kind: PropertyKind ->
                val parameter = kind.create(PropertyNaming.freeName(kind.defaultName, customEvent.parameters.map { it.name }, BlockTypeKind.ACTOR))
                addRejection = onCommandIfValid(Invocation(AddCustomEventParameter, AddCustomEventParameter.Input(name, parameter)))
            },
        )
    }
    addRejection?.let { FieldErrorText(it.toFieldError()) }
    if (customEvent.parameters.isEmpty()) {
        Text(text = stringResource(Res.string.custom_event_parameters_none), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    val itemKeys = remember { ListItemKeys<PropertyDefinition>() }
    val keys = remember(itemKeys, customEvent.parameters) { itemKeys.update(customEvent.parameters) }
    customEvent.parameters.forEachIndexed { index, parameter ->
        key(keys[index]) {
            val otherParameterNames = customEvent.parameters.map { it.name }.filter { it != parameter.name }
            NamedValueRow(
                parameter = parameter,
                isValidName = { PropertyNaming.validateLocal(it, otherParameterNames, BlockTypeKind.ACTOR) == null },
                onChange = { onCommand(Invocation(EditCustomEventParameter, EditCustomEventParameter.Input(name, parameter.name, it))) {} },
                onRename = { onCommandIfValid(Invocation(EditCustomEventParameter, EditCustomEventParameter.Input(name, parameter.name, parameter.withName(it)))) },
                onRemove = { onCommand(Invocation(RemoveCustomEventParameter, RemoveCustomEventParameter.Input(name, parameter.name))) {} },
                isParameter = true,
            )
        }
    }
}

@Composable
private fun UseLine(
    label: StringResource,
    none: StringResource,
    names: List<String>,
) = Text(
    text = if (names.isEmpty()) stringResource(none) else stringResource(label, names.joinToString(", ")),
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)
