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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.pandulapeter.kubrikoCreator.actors.PropertyKind
import com.pandulapeter.kubrikoCreator.actors.PropertyNaming
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.ListItemKeys
import com.pandulapeter.kubrikoCreator.ui.components.MenuIconButton
import com.pandulapeter.kubrikoCreator.ui.components.RightClickMenu
import com.pandulapeter.kubrikoCreator.ui.components.WithTooltip
import com.pandulapeter.kubrikoCreator.ui.components.rememberMenuAnchor
import com.pandulapeter.kubrikoCreator.ui.components.rememberRightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorMotion
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_add_first_local_value
import kubriko.creator.generated.resources.action_add_local_value
import kubriko.creator.generated.resources.ic_add
import kubriko.creator.generated.resources.local_values
import kubriko.creator.generated.resources.local_values_hint
import org.jetbrains.compose.resources.painterResource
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
    modifier = modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, bottom = 8.dp).animateContentSize(CreatorMotion.medium()),
    verticalArrangement = Arrangement.spacedBy(6.dp),
) {
    val takenNames = event.parameters.map { it.name } + scope.properties.map { it.name }
    val onKindSelected: (PropertyKind) -> Unit = { kind ->
        actions.addLocalValue(eventIndex, kind.create(PropertyNaming.freeName(kind.defaultName, takenNames + event.locals.map { it.name }, scope.kind)))
    }
    val itemKeys = remember { ListItemKeys<PropertyDefinition>() }
    if (event.locals.isEmpty()) {
        FirstLocalValueButton(onKindSelected)
        return@Column
    }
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
            onSelected = onKindSelected,
        )
    }
    val keys = remember(itemKeys, event.locals) { itemKeys.update(event.locals) }
    val arrivals = rememberArrivals()
    event.locals.forEachIndexed { index, local ->
        key(keys[index]) {
            val otherNames = takenNames + event.locals.map { it.name }.filter { it != local.name }
            NamedValueRow(
                parameter = local,
                isValidName = { PropertyNaming.validateLocal(it, otherNames, scope.kind) == null },
                onChange = { actions.editLocalValue(eventIndex, local.name, it) },
                onRename = { actions.renameLocalValue(eventIndex, local, it) },
                onRemove = { actions.removeLocalValue(eventIndex, local.name) },
                modifier = Modifier.fadesInOnArrival(arrivals),
            )
        }
    }
}

/**
 * What an Event without local values shows: a quiet button adding the first one, explaining them in its tooltip, rather
 * than a header and a hint on every Event.
 */
@Composable
private fun FirstLocalValueButton(onKindSelected: (PropertyKind) -> Unit) = Box {
    val menu = rememberRightClickMenuState()
    val anchor = rememberMenuAnchor(menu)
    WithTooltip(stringResource(Res.string.local_values_hint)) {
        TextButton(
            modifier = anchor.modifier.height(28.dp),
            contentPadding = PaddingValues(horizontal = 6.dp),
            colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.onSurfaceVariant),
            onClick = anchor::open,
        ) {
            Icon(
                modifier = Modifier.size(14.dp),
                painter = painterResource(Res.drawable.ic_add),
                contentDescription = null,
            )
            Text(
                modifier = Modifier.padding(start = 4.dp),
                text = stringResource(Res.string.action_add_first_local_value),
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
    RightClickMenu(
        state = menu,
        actions = LocalValues.KINDS.map { kind -> ContextAction(label = stringResource(kind.title), icon = kind.icon) { onKindSelected(kind) } },
    )
}
