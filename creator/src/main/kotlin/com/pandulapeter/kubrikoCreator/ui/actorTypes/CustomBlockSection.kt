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

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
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
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.CustomBlockNaming
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.PropertyNaming
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.ui.components.BufferedTextField
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.FieldErrorText
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.MenuIconButton
import com.pandulapeter.kubrikoCreator.ui.components.RightClickMenu
import com.pandulapeter.kubrikoCreator.ui.components.hoverReveal
import com.pandulapeter.kubrikoCreator.ui.components.rememberHoverRevealState
import com.pandulapeter.kubrikoCreator.ui.components.rememberRightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.components.revealedWhen
import com.pandulapeter.kubrikoCreator.ui.components.rightClickMenu
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorMotion
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_add_parameter
import kubriko.creator.generated.resources.action_remove
import kubriko.creator.generated.resources.custom_block_description
import kubriko.creator.generated.resources.custom_block_name
import kubriko.creator.generated.resources.custom_block_parameters
import kubriko.creator.generated.resources.custom_block_parameters_none
import kubriko.creator.generated.resources.ic_add
import kubriko.creator.generated.resources.ic_close
import kubriko.creator.generated.resources.property_name
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * What a custom Block is, above its Blocks: its name (renamed with every call once it is typed), what it does, how it
 * reads, and its parameters, each with the value a call that gives it nothing gets.
 *
 * @param otherNames The names of the type's other custom Blocks, which it can't take.
 * @param scope The scope of the type, whose Properties no parameter may be named like.
 * @param ownCategories The palette categories of the project's own, which it can join.
 */
@Composable
internal fun CustomBlockSection(
    event: EventDefinition,
    otherNames: List<String>,
    scope: BlockScope,
    actions: BlockTypeEditorActions,
    ownCategories: List<String> = emptyList(),
    modifier: Modifier = Modifier,
) = Column(
    modifier = modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp).animateContentSize(CreatorMotion.medium()),
    verticalArrangement = Arrangement.spacedBy(6.dp),
) {
    val name = event.name ?: return@Column
    var renameRejection by remember(name) { mutableStateOf<Rejection?>(null) }
    CommittedNameField(
        modifier = Modifier.fillMaxWidth(),
        name = name,
        label = Res.string.custom_block_name,
        isValid = { CustomBlockNaming.validate(it, otherNames) == null },
        onRename = { actions.renameCustomBlock(name, it) },
        rejection = renameRejection,
        onRejectionChange = { renameRejection = it },
    )
    renameRejection?.let { FieldErrorText(it.toFieldError()) }
    BufferedTextField(
        modifier = Modifier.fillMaxWidth(),
        value = event.description.orEmpty(),
        onValueChange = { actions.setCustomBlockDescription(name, it) },
        label = stringResource(Res.string.custom_block_description),
    )
    CustomBlockReading(
        event = event,
        ownCategories = ownCategories,
        typeName = scope.typeName,
        actions = actions,
    )
    ParametersHeader(
        onAdded = { kind ->
            val taken = event.parameters.map { it.name } + scope.properties.map { it.name }
            actions.addParameter(name, kind.create(PropertyNaming.freeName(kind.defaultName, taken, scope.kind)))
        },
    )
    if (event.parameters.isEmpty()) {
        Text(
            text = stringResource(Res.string.custom_block_parameters_none),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val propertyNames = scope.properties.map { it.name }
    val itemKeys = remember { ListItemKeys<PropertyDefinition>() }
    val keys = remember(itemKeys, event.parameters) { itemKeys.update(event.parameters) }
    val arrivals = rememberArrivals()
    event.parameters.forEachIndexed { index, parameter ->
        key(keys[index]) {
            val otherParameterNames = event.parameters.map { it.name }.filter { it != parameter.name }
            NamedValueRow(
                parameter = parameter,
                isValidName = { PropertyNaming.validateLocal(it, otherParameterNames + propertyNames, scope.kind) == null },
                onChange = { actions.editParameter(name, parameter.name, it) },
                onRename = { actions.renameParameter(name, parameter, it) },
                onRemove = { actions.removeParameter(name, parameter.name) },
                choices = ReferenceChoices(scope.actorTypeNames, scope.audioFiles, scope.sceneNames),
                isParameter = true,
                modifier = Modifier.fadesInOnArrival(arrivals),
            )
        }
    }
}

@Composable
private fun ParametersHeader(onAdded: (PropertyKind) -> Unit) = Row(
    modifier = Modifier.fillMaxWidth(),
    verticalAlignment = Alignment.CenterVertically,
) {
    Text(
        modifier = Modifier.weight(1f),
        text = stringResource(Res.string.custom_block_parameters),
        style = MaterialTheme.typography.labelLarge,
    )
    MenuIconButton(
        icon = Res.drawable.ic_add,
        label = Res.string.action_add_parameter,
        options = BlockArgument.PARAMETER_KINDS,
        optionText = { stringResource(it.title) },
        optionIcon = { it.icon },
        onSelected = onAdded,
    )
}
