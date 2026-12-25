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
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.FieldErrorText
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.RightClickMenu
import com.pandulapeter.kubrikoCreator.ui.components.hoverReveal
import com.pandulapeter.kubrikoCreator.ui.components.rememberHoverRevealState
import com.pandulapeter.kubrikoCreator.ui.components.rememberRightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.components.revealedWhen
import com.pandulapeter.kubrikoCreator.ui.components.rightClickMenu
import com.pandulapeter.kubrikoCreator.ui.toFieldError
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_remove
import kubriko.creator.generated.resources.ic_close
import kubriko.creator.generated.resources.property_name
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * One value an Event's Blocks read like a Property (a parameter, or a local value): its kind, its name (renamed with what
 * reads it once it is typed), and what it starts as, or for a parameter ([isParameter]) what it is when it isn't given.
 */
@Composable
internal fun NamedValueRow(
    parameter: PropertyDefinition,
    isValidName: (String) -> Boolean,
    onChange: (PropertyDefinition) -> Unit,
    onRename: (String) -> Rejection?,
    onRemove: () -> Unit,
    choices: ReferenceChoices = ReferenceChoices(),
    isParameter: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val hover = rememberHoverRevealState()
    val menu = rememberRightClickMenuState()
    var renameRejection by remember(parameter.name) { mutableStateOf<Rejection?>(null) }
    Column(
        modifier = modifier.fillMaxWidth().hoverReveal(hover).rightClickMenu(menu),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                modifier = Modifier.size(16.dp),
                painter = painterResource(PropertyKind.of(parameter).icon),
                contentDescription = stringResource(PropertyKind.of(parameter).title),
                tint = MaterialTheme.colorScheme.tertiary,
            )
            CommittedNameField(
                modifier = Modifier.weight(1f),
                name = parameter.name,
                label = Res.string.property_name,
                isValid = isValidName,
                onRename = onRename,
                rejection = renameRejection,
                onRejectionChange = { renameRejection = it },
            )
            Box {
                IconActionButton(modifier = Modifier.revealedWhen(hover.isActive), icon = Res.drawable.ic_close, label = Res.string.action_remove, onClick = onRemove)
                RightClickMenu(menu, listOf(ContextAction(stringResource(Res.string.action_remove), Res.drawable.ic_close, isDestructive = true, onClick = onRemove)))
            }
        }
        renameRejection?.let { FieldErrorText(it.toFieldError(), Modifier.padding(start = 22.dp)) }
        Box(modifier = Modifier.padding(start = 22.dp)) {
            InitialValueField(parameter, choices, onChange, if (isParameter) InitialValueWording.PARAMETER else InitialValueWording.PROPERTY)
        }
    }
}
