/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.story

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
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.semantics.focused
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.ui.HealthFindingPlace
import com.pandulapeter.kubrikoCreator.ui.HealthMarker
import com.pandulapeter.kubrikoCreator.ui.ListShortcut
import com.pandulapeter.kubrikoCreator.ui.LocalHealthHints
import com.pandulapeter.kubrikoCreator.ui.actorTypes.accent
import com.pandulapeter.kubrikoCreator.ui.actorTypes.icon
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.AccentIcon
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.RightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.components.RowActionsButton
import com.pandulapeter.kubrikoCreator.ui.components.hoverReveal
import com.pandulapeter.kubrikoCreator.ui.components.rememberHoverRevealState
import com.pandulapeter.kubrikoCreator.ui.components.revealedWhen
import com.pandulapeter.kubrikoCreator.ui.components.rightClickMenu
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_more_options
import kubriko.creator.generated.resources.action_new_beat
import kubriko.creator.generated.resources.ic_add
import kubriko.creator.generated.resources.ic_page
import org.jetbrains.compose.resources.painterResource

/**
 * One row of the outline: a storyline, with a button adding a beat at its end, or a beat with what happens in it and the page
 * it is described on. A quiet mark says that something about it is worth a look, and a beat never reached is faded.
 *
 * @param isAtKeys Whether the outline holds the focus with the keys at this row. The row itself never takes the focus, and its
 *   buttons only while it is the one selected, so that Tab doesn't lead through every row.
 * @param onChosen Does what a key pressed at the row does too.
 */
@Composable
internal fun StoryOutlineRow(
    row: StoryRow,
    isSelected: Boolean,
    isAtKeys: Boolean,
    menu: RightClickMenuState,
    onClick: () -> Unit,
    onOpen: () -> Unit,
    onNewBeat: () -> Unit,
    onRename: () -> Unit,
    onChosen: (ListShortcut) -> Unit,
    modifier: Modifier = Modifier,
) {
    val hover = rememberHoverRevealState()
    val actions = storyRowActions(row, onOpen, onNewBeat, onRename, onChosen)
    Row(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 36.dp)
            .background(if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerLow)
            .semantics {
                selected = isSelected
                if (isAtKeys) focused = true
            }
            .then(if (isAtKeys) Modifier.border(1.dp, MaterialTheme.colorScheme.outline) else Modifier)
            .focusProperties { canFocus = false }
            .clickable(onClick = onClick)
            .rightClickMenu(menu)
            .hoverReveal(hover)
            .padding(start = if (row.beat == null) 12.dp else BEAT_INDENT, end = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (row.beat == null) AccentIcon(icon = BlockTypeKind.MANAGER.icon, accent = BlockTypeKind.MANAGER.accent, size = 20.dp)
        StoryRowText(row, Modifier.weight(1f))
        Row(verticalAlignment = Alignment.CenterVertically) {
            HealthMarker(findingsOf(row))
            if (row.beat == null) {
                IconActionButton(
                    modifier = Modifier.focusProperties { canFocus = isSelected },
                    icon = Res.drawable.ic_add,
                    label = Res.string.action_new_beat,
                    onClick = onNewBeat,
                )
            }
            RowActionsButton(
                modifier = Modifier.revealedWhen(hover.isActive || menu.isOpen || isAtKeys).focusProperties { canFocus = isSelected },
                menu = menu,
                actions = actions,
                label = Res.string.action_more_options,
            )
        }
    }
}

/**
 * What is worth a look about what [row] shows, a storyline's own without its beats'.
 */
@Composable
internal fun findingsOf(row: StoryRow) = LocalHealthHints.current.ofPlace(HealthFindingPlace.Type(row.storyline.name)).let { findings ->
    row.beat?.let(findings::aboutBeat) ?: findings.aboutNoBeat(row.storyline)
}

@Composable
private fun StoryRowText(row: StoryRow, modifier: Modifier) = Column(
    modifier = modifier.padding(vertical = 6.dp),
    verticalArrangement = Arrangement.spacedBy(2.dp),
) {
    val beat = row.beat
    val event = beat?.let(row.storyline::eventOf)
    Text(
        text = row.name,
        style = if (beat == null) MaterialTheme.typography.titleSmall else MaterialTheme.typography.bodyMedium,
        color = if (beat?.isReached == false) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    (if (event == null) row.storyline.type.description else event.description)?.takeIf { it.isNotBlank() }?.let { description ->
        Text(
            text = description,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    event?.page?.let { page ->
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                modifier = Modifier.size(12.dp),
                painter = painterResource(Res.drawable.ic_page),
                contentDescription = null,
                tint = Accent.SCREENPLAY.color,
            )
            Text(
                text = page,
                style = MaterialTheme.typography.bodySmall,
                color = Accent.SCREENPLAY.color,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
