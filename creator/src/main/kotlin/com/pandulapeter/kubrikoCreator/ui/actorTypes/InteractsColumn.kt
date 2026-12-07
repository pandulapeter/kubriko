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
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.GamepadButtonChoice
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetInteracts
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.LabeledSwitch
import com.pandulapeter.kubrikoCreator.ui.components.MenuButton
import com.pandulapeter.kubrikoCreator.ui.components.PanelHeader
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.actor_type_interaction
import kubriko.creator.generated.resources.actor_type_interacts
import kubriko.creator.generated.resources.actor_type_interacts_and_by
import kubriko.creator.generated.resources.actor_type_interacts_by
import kubriko.creator.generated.resources.actor_type_interacts_inherited
import kubriko.creator.generated.resources.actor_type_interacts_off
import kubriko.creator.generated.resources.actor_type_interacts_on
import kubriko.creator.generated.resources.actor_type_interacts_taken
import kubriko.creator.generated.resources.ic_select
import org.jetbrains.compose.resources.stringResource

/**
 * Whether an Actor type's Actors interact with what other Actors offer, as a player does, and by which key and gamepad button: only one
 * type of a game does, so it is switched off while another does, and a child of that type interacts as its parent does.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun InteractsColumn(
    definition: ActorTypeDefinition,
    family: ActorTypeFamily?,
    onChange: (SetInteracts.Input) -> Unit,
    modifier: Modifier = Modifier,
) = Column(
    modifier = modifier,
) {
    PanelHeader(
        icon = Res.drawable.ic_select,
        accent = Accent.CAST,
        title = stringResource(Res.string.actor_type_interaction),
    )
    Column(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val interactor = family?.interactorType
        val isInherited = interactor != null && interactor != definition.name && family.interacts(definition.name)
        LabeledSwitch(
            label = stringResource(Res.string.actor_type_interacts),
            checked = definition.interacts != null || isInherited,
            onCheckedChange = { onChange(SetInteracts.Input(definition.name, interacts = it)) },
            enabled = interactor == null || interactor == definition.name,
        )
        definition.interacts?.let { interacts ->
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                itemVerticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(Res.string.actor_type_interacts_by),
                    style = MaterialTheme.typography.bodySmall,
                )
                KeyChoiceButton(
                    key = interacts.key,
                    onSelected = { onChange(SetInteracts.Input(definition.name, key = it)) },
                )
                Text(
                    text = stringResource(Res.string.actor_type_interacts_and_by),
                    style = MaterialTheme.typography.bodySmall,
                )
                MenuButton(
                    label = stringResource(interacts.button.title),
                    options = listOf(null) + GamepadButtonChoice.entries,
                    optionText = { stringResource(it.title) },
                    onSelected = { onChange(SetInteracts.Input(definition.name, button = it, removesButton = it == null)) },
                )
            }
        }
        Text(
            text = when {
                definition.interacts != null -> stringResource(Res.string.actor_type_interacts_on)
                isInherited -> stringResource(Res.string.actor_type_interacts_inherited, interactor)
                interactor != null -> stringResource(Res.string.actor_type_interacts_taken, interactor)
                else -> stringResource(Res.string.actor_type_interacts_off)
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
