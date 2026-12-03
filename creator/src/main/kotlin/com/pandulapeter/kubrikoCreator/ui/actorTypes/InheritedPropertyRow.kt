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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.RightClickMenu
import com.pandulapeter.kubrikoCreator.ui.components.hoverReveal
import com.pandulapeter.kubrikoCreator.ui.components.rememberHoverRevealState
import com.pandulapeter.kubrikoCreator.ui.components.rememberRightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.components.revealedWhen
import com.pandulapeter.kubrikoCreator.ui.components.rightClickMenu
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_find_usages
import kubriko.creator.generated.resources.action_use_inherited_value
import kubriko.creator.generated.resources.actor_type_inherited_property
import kubriko.creator.generated.resources.ic_search
import kubriko.creator.generated.resources.ic_undo
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * A Property the type gets from its parent: its name, where it comes from, and its initial value, which the type can have
 * one of its own of.
 *
 * @param onValueRemoved Goes back to the parent's initial value, offered while the type has its own.
 */
@Composable
internal fun InheritedPropertyRow(
    inherited: InheritedProperty,
    choices: ReferenceChoices,
    onChange: (PropertyDefinition) -> Unit,
    onValueRemoved: () -> Unit,
    onFindUsages: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val hover = rememberHoverRevealState()
    val menu = rememberRightClickMenuState()
    val kind = PropertyKind.of(inherited.property)
    val useInherited = stringResource(Res.string.action_use_inherited_value, inherited.owner)
    Column(
        modifier = modifier.hoverReveal(hover).rightClickMenu(menu),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                modifier = Modifier.size(16.dp),
                painter = painterResource(kind.icon),
                contentDescription = stringResource(kind.title),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                modifier = Modifier.weight(1f),
                text = stringResource(Res.string.actor_type_inherited_property, inherited.property.name, inherited.owner),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box {
                if (inherited.hasOwnValue) {
                    IconActionButton(modifier = Modifier.revealedWhen(hover.isActive), icon = Res.drawable.ic_undo, label = useInherited, onClick = onValueRemoved)
                }
                RightClickMenu(
                    menu,
                    listOfNotNull(
                        onFindUsages?.let { ContextAction(stringResource(Res.string.action_find_usages), Res.drawable.ic_search, onClick = it) },
                        if (inherited.hasOwnValue) ContextAction(useInherited, Res.drawable.ic_undo, onClick = onValueRemoved) else null,
                    ),
                )
            }
        }
        Row(
            modifier = Modifier.padding(start = 22.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            InitialValueField(inherited.property, choices, onChange)
        }
    }
}
