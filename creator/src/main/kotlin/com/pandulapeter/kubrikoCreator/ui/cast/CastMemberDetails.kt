/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.cast

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.cast.DeleteCastMember
import com.pandulapeter.kubrikoCreator.commands.cast.SetCastMemberDetails
import com.pandulapeter.kubrikoCreator.commands.cast.SetCastMemberValue
import com.pandulapeter.kubrikoCreator.ui.HealthFindingPlace
import com.pandulapeter.kubrikoCreator.ui.HealthHintsList
import com.pandulapeter.kubrikoCreator.ui.actorTypes.ActorTypeChoice
import com.pandulapeter.kubrikoCreator.ui.actorTypes.InitialValueField
import com.pandulapeter.kubrikoCreator.ui.actorTypes.ReferenceChoices
import com.pandulapeter.kubrikoCreator.ui.actorTypes.RenamableName
import com.pandulapeter.kubrikoCreator.ui.actorTypes.SpriteChoices
import com.pandulapeter.kubrikoCreator.ui.actorTypes.icon
import com.pandulapeter.kubrikoCreator.ui.actorTypes.isMissingChoice
import com.pandulapeter.kubrikoCreator.ui.actorTypes.missingChoiceLabel
import com.pandulapeter.kubrikoCreator.ui.actorTypes.spriteLabel
import com.pandulapeter.kubrikoCreator.ui.actorTypes.title
import com.pandulapeter.kubrikoCreator.ui.components.BufferedTextField
import com.pandulapeter.kubrikoCreator.ui.components.FieldError
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import com.pandulapeter.kubrikoCreator.ui.components.TypedEdits
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_cast_value_of_type
import kubriko.creator.generated.resources.action_delete_cast_member
import kubriko.creator.generated.resources.action_open_actor_type
import kubriko.creator.generated.resources.cast_member_actor_type
import kubriko.creator.generated.resources.cast_member_description
import kubriko.creator.generated.resources.cast_member_name_placeholder
import kubriko.creator.generated.resources.cast_member_portrait
import kubriko.creator.generated.resources.cast_member_portrait_none
import kubriko.creator.generated.resources.cast_member_title
import kubriko.creator.generated.resources.cast_member_values
import kubriko.creator.generated.resources.cast_member_values_none
import kubriko.creator.generated.resources.command_rename_cast_member
import kubriko.creator.generated.resources.ic_delete
import kubriko.creator.generated.resources.ic_open_in_new
import kubriko.creator.generated.resources.ic_undo
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * Who [member] is: its name (renamed in place, with everything naming it), its Actor type, what the player sees it called,
 * who it is, its portrait, and the values it has for the Properties of its type.
 *
 * @param typeChoices The Actor types it can be of.
 * @param onRename Renames it, or returns why the name can't be used.
 * @param onTypeSelected Opens the editor of its type.
 */
@Composable
internal fun CastMemberDetails(
    member: CastMemberDefinition,
    properties: List<MemberProperty>,
    typeChoices: List<String>,
    sprites: SpriteChoices,
    choices: ReferenceChoices,
    onCommand: (Invocation<*>, onSuccess: () -> Unit) -> Unit,
    onCommandIfValid: (Invocation<*>) -> Rejection?,
    onRename: (String) -> FieldError?,
    onTypeSelected: (String) -> Unit,
    modifier: Modifier = Modifier,
) = Column(
    modifier = modifier.padding(16.dp),
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    val name = member.name
    val onDetails = { input: SetCastMemberDetails.Input -> onCommand(Invocation(SetCastMemberDetails, input)) {} }
    Row(verticalAlignment = Alignment.CenterVertically) {
        RenamableName(
            modifier = Modifier.weight(1f),
            name = name,
            placeholder = Res.string.cast_member_name_placeholder,
            renameLabel = Res.string.command_rename_cast_member,
            onRename = onRename,
            style = MaterialTheme.typography.titleLarge,
        )
        IconActionButton(
            icon = Res.drawable.ic_delete,
            label = Res.string.action_delete_cast_member,
            onClick = { onCommand(Invocation(DeleteCastMember, DeleteCastMember.Input(name))) {} },
        )
    }
    HealthHintsList(HealthFindingPlace.CastMember(name))
    LabeledChoice(stringResource(Res.string.cast_member_actor_type)) {
        ActorTypeChoice(member.actorType, typeChoices) { onDetails(SetCastMemberDetails.Input(name, actorType = it)) }
        if (member.actorType in typeChoices) {
            IconActionButton(icon = Res.drawable.ic_open_in_new, label = Res.string.action_open_actor_type, onClick = { onTypeSelected(member.actorType) })
        }
    }
    key(name) {
        BufferedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = member.title.orEmpty(),
            onValueChange = { onDetails(SetCastMemberDetails.Input(name, title = it)) },
            label = stringResource(Res.string.cast_member_title),
            placeholder = name,
        )
        BufferedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = member.description.orEmpty(),
            onValueChange = { onDetails(SetCastMemberDetails.Input(name, description = it)) },
            label = stringResource(Res.string.cast_member_description),
        )
    }
    LabeledChoice(stringResource(Res.string.cast_member_portrait)) {
        val portrait = member.portrait.orEmpty()
        val isMissing = isMissingChoice(portrait, sprites.paths)
        SearchableChoiceButton(
            label = when {
                isMissing -> missingChoiceLabel(portrait)
                portrait.isEmpty() -> stringResource(Res.string.cast_member_portrait_none)
                else -> spriteLabel(portrait)
            },
            options = listOf("") + sprites.paths,
            optionText = { if (it.isEmpty()) stringResource(Res.string.cast_member_portrait_none) else spriteLabel(it) },
            onSelected = { onDetails(SetCastMemberDetails.Input(name, portrait = it)) },
            isMissing = isMissing,
        )
    }
    Text(modifier = Modifier.padding(top = 8.dp), text = stringResource(Res.string.cast_member_values), style = MaterialTheme.typography.labelLarge)
    if (properties.isEmpty()) {
        Text(text = stringResource(Res.string.cast_member_values_none), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    properties.forEach { value ->
        key(name, value.property.name) {
            MemberValue(
                value = value,
                choices = choices,
                onChange = { onCommandIfValid(Invocation(SetCastMemberValue, SetCastMemberValue.Input(name, value.property.name, it, isTyped = TypedEdits.isTyping))) },
                onReset = { onCommand(Invocation(SetCastMemberValue, SetCastMemberValue.Input(name, value.property.name))) {} },
            )
        }
    }
}

@Composable
private fun LabeledChoice(
    label: String,
    choice: @Composable () -> Unit,
) = Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
) {
    Text(text = label, style = MaterialTheme.typography.labelMedium)
    choice()
}

/**
 * One Property's value, in the color of what is changed while it is the member's own, with a button giving it the type's again.
 */
@Composable
private fun MemberValue(
    value: MemberProperty,
    choices: ReferenceChoices,
    onChange: (PropertyDefinition) -> Unit,
    onReset: () -> Unit,
) = Column(
    modifier = Modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(4.dp),
) {
    val kind = PropertyKind.of(value.property)
    Row(
        modifier = Modifier.heightIn(min = 32.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            modifier = Modifier.size(16.dp),
            painter = painterResource(kind.icon),
            contentDescription = stringResource(kind.title),
            tint = MaterialTheme.colorScheme.tertiary,
        )
        Text(
            modifier = Modifier.weight(1f),
            text = value.property.name,
            style = MaterialTheme.typography.bodyMedium,
            color = if (value.isOwn) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        if (value.isOwn) IconActionButton(icon = Res.drawable.ic_undo, label = Res.string.action_cast_value_of_type, onClick = onReset)
    }
    Box(modifier = Modifier.padding(start = 22.dp)) { InitialValueField(value.property, choices, onChange) }
}
