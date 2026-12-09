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
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.LocalValues
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyNaming
import com.pandulapeter.kubrikoCreator.ui.components.MenuIconButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_add_local_value
import kubriko.creator.generated.resources.ic_add
import kubriko.creator.generated.resources.local_values
import kubriko.creator.generated.resources.local_values_none
import org.jetbrains.compose.resources.stringResource

/**
 * The local values of [event], the Event at [eventIndex]: numbers, texts, and toggles only its Blocks use, each with the
 * value it starts from every time the Event runs.
 *
 * @param scope The scope of the type, whose Properties no local value may be named like.
 */
@Composable
internal fun LocalValuesSection(
    event: EventDefinition,
    eventIndex: Int,
    scope: BlockScope,
    actions: BlockTypeEditorActions,
    modifier: Modifier = Modifier,
) = Column(
    modifier = modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp),
    verticalArrangement = Arrangement.spacedBy(6.dp),
) {
    val takenNames = event.parameters.map { it.name } + scope.properties.map { it.name }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            modifier = Modifier.weight(1f),
            text = stringResource(Res.string.local_values),
            style = MaterialTheme.typography.labelLarge,
        )
        MenuIconButton(
            icon = Res.drawable.ic_add,
            label = Res.string.action_add_local_value,
            options = LocalValues.KINDS,
            optionText = { stringResource(it.title) },
            optionIcon = { it.icon },
            onSelected = { kind -> actions.addLocalValue(eventIndex, kind.create(PropertyNaming.freeName(kind.defaultName, takenNames + event.locals.map { it.name }, scope.kind))) },
        )
    }
    if (event.locals.isEmpty()) {
        Text(
            text = stringResource(Res.string.local_values_none),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
    val itemKeys = remember { ListItemKeys<PropertyDefinition>() }
    val keys = remember(itemKeys, event.locals) { itemKeys.update(event.locals) }
    event.locals.forEachIndexed { index, local ->
        key(keys[index]) {
            val otherNames = takenNames + event.locals.map { it.name }.filter { it != local.name }
            NamedValueRow(
                parameter = local,
                isValidName = { PropertyNaming.validateLocal(it, otherNames, scope.kind) == null },
                onChange = { actions.editLocalValue(eventIndex, local.name, it) },
                onRename = { actions.renameLocalValue(eventIndex, local, it) },
                onRemove = { actions.removeLocalValue(eventIndex, local.name) },
            )
        }
    }
}
