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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.RowActionsButton
import com.pandulapeter.kubrikoCreator.ui.components.flashBackground
import com.pandulapeter.kubrikoCreator.ui.components.hoverReveal
import com.pandulapeter.kubrikoCreator.ui.components.rememberHoverRevealState
import com.pandulapeter.kubrikoCreator.ui.components.rememberRightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.components.revealedWhen
import com.pandulapeter.kubrikoCreator.ui.components.rightClickMenu
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_more_options
import org.jetbrains.compose.resources.painterResource

/**
 * The heading of an Event on a type's page, reading as its [title], and while it is open, the fields that say when it happens
 * and its own [section] under it.
 *
 * @param isShown Whether the Event is the one the palette adds to.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun PageHeading(
    title: String,
    event: EventDefinition,
    isShown: Boolean,
    isOpen: Boolean,
    scope: BlockScope,
    changes: EventSubjectChanges,
    onClick: () -> Unit,
    actions: List<ContextAction>,
    flashKey: Any?,
    modifier: Modifier = Modifier,
    section: @Composable () -> Unit,
) = Column(
    modifier = modifier.fillMaxWidth().padding(top = 12.dp),
) {
    val hover = rememberHoverRevealState()
    val menu = rememberRightClickMenuState()
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .then(if (isShown) Modifier.background(Accent.EVENT.container) else Modifier)
            .flashBackground(flashKey, Accent.EVENT.color)
            .selectable(selected = isShown, onClick = onClick)
            .semantics { heading() }
            .hoverReveal(hover)
            .rightClickMenu(menu)
            .heightIn(min = 32.dp)
            .padding(start = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            modifier = Modifier.size(16.dp),
            painter = painterResource(event.type.icon),
            contentDescription = null,
            tint = Accent.EVENT.color,
        )
        Text(
            modifier = Modifier.weight(1f).padding(vertical = 4.dp),
            text = title,
            style = MaterialTheme.typography.titleSmall,
        )
        RowActionsButton(
            modifier = Modifier.revealedWhen(hover.isActive || menu.isOpen),
            menu = menu,
            actions = actions,
            label = Res.string.action_more_options,
        )
    }
    if (isOpen) {
        FlowRow(
            modifier = Modifier.padding(start = 32.dp, top = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            EventSubjectFields(event, scope, changes)
        }
        section()
    }
}
