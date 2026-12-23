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
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.semantics.focused
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.ListItemKeys
import com.pandulapeter.kubrikoCreator.ui.components.RightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.components.RowActionsButton
import com.pandulapeter.kubrikoCreator.ui.components.flashBackground
import com.pandulapeter.kubrikoCreator.ui.components.hoverReveal
import com.pandulapeter.kubrikoCreator.ui.components.rememberHoverRevealState
import com.pandulapeter.kubrikoCreator.ui.components.rememberRightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.components.revealedWhen
import com.pandulapeter.kubrikoCreator.ui.components.rightClickMenu
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_more_options
import kubriko.creator.generated.resources.action_remove_event
import kubriko.creator.generated.resources.event_instead_of_parents
import kubriko.creator.generated.resources.ic_close
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * One Event of the Event list: selected by a click, and dragged to where it should run among the others.
 *
 * @param key The Event's [ListItemKeys] key, which a drag carries, since its index may change before it is dropped.
 *
 * @param isDropAbove Whether a dragged Event would land right before this one, which a line above it shows.
 * @param isDropBelow Whether a dragged Event would land right after this one (the last), which a line below it shows.
 * @param blockDropLook How it shows a Block dragged in the editor: outlined while it would go into this Event, faded while
 *   this Event can't take it.
 * @param actions What its [menu] offers ([eventRowActions]).
 * @param isAtKeys Whether the list holds the focus with the keys at this Event. The row itself never takes the focus, and its
 *   buttons only while it is the Event shown, so that Tab doesn't lead through every row.
 * @param isInsteadOfParents Whether what the parent does at that moment is left out, which it says.
 */
@Composable
internal fun EventListItem(
    event: EventDefinition,
    scope: BlockScope,
    key: Long,
    isSelected: Boolean,
    dragState: ListDragState<Long>?,
    isDropAbove: Boolean,
    isDropBelow: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit,
    flashKey: Any?,
    modifier: Modifier = Modifier,
    blockDropLook: BlockDropLook = BlockDropLook.NONE,
    isInsteadOfParents: Boolean = false,
    actions: List<ContextAction> = emptyList(),
    menu: RightClickMenuState = rememberRightClickMenuState(),
    isAtKeys: Boolean = false,
) {
    val hover = rememberHoverRevealState()
    val isPointedAt = hover.isActive || menu.isOpen || isAtKeys
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 36.dp)
            .alpha(if (dragState?.dragged == key || blockDropLook == BlockDropLook.REFUSED) 0.4f else 1f)
            .then(if (isSelected) Modifier.background(Accent.EVENT.container) else Modifier)
            .then(if (blockDropLook == BlockDropLook.HOVERED) Modifier.border(DROP_LINE_THICKNESS, MaterialTheme.colorScheme.primary) else Modifier)
            .flashBackground(flashKey, Accent.EVENT.color)
            .dropLines(isDropAbove, isDropBelow)
            .then(if (dragState == null) Modifier else Modifier.listDragSource(dragState) { key })
            .semantics {
                selected = isSelected
                if (isAtKeys) focused = true
            }
            .then(if (isAtKeys) Modifier.border(1.dp, MaterialTheme.colorScheme.outline) else Modifier)
            .focusProperties { canFocus = false }
            .clickable { if (dragState?.isClickAfterDrag != true) onClick() }
            .hoverReveal(hover)
            .then(if (actions.isEmpty()) Modifier else Modifier.rightClickMenu(menu))
            .padding(start = 12.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            modifier = Modifier.size(16.dp),
            painter = painterResource(event.type.icon),
            contentDescription = null,
            tint = Accent.EVENT.color,
        )
        Column(
            modifier = Modifier.weight(1f).padding(vertical = 4.dp),
        ) {
            Text(
                text = event.titleIn(scope),
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            listOfNotNull(event.detailIn(scope), if (isInsteadOfParents) stringResource(Res.string.event_instead_of_parents) else null).forEach { detail ->
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        if (actions.isNotEmpty()) {
            RowActionsButton(
                modifier = Modifier.revealedWhen(isPointedAt).focusProperties { canFocus = isSelected },
                menu = menu,
                actions = actions,
                label = Res.string.action_more_options,
            )
        }
        IconActionButton(
            modifier = Modifier.revealedWhen(isPointedAt).focusProperties { canFocus = isSelected },
            icon = Res.drawable.ic_close,
            label = Res.string.action_remove_event,
            onClick = onRemove,
        )
    }
}
