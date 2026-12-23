/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.git

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.git.ChangeEntry
import com.pandulapeter.kubrikoCreator.git.ChangeKind
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.RightClickMenu
import com.pandulapeter.kubrikoCreator.ui.components.WithTooltip
import com.pandulapeter.kubrikoCreator.ui.components.hoverReveal
import com.pandulapeter.kubrikoCreator.ui.components.rememberHoverRevealState
import com.pandulapeter.kubrikoCreator.ui.components.rememberRightClickMenuState
import com.pandulapeter.kubrikoCreator.ui.components.revealedWhen
import com.pandulapeter.kubrikoCreator.ui.components.rightClickMenu
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_discard_changes
import kubriko.creator.generated.resources.action_discard_changes_to
import kubriko.creator.generated.resources.action_open_change
import kubriko.creator.generated.resources.git_change_added
import kubriko.creator.generated.resources.git_change_added_description
import kubriko.creator.generated.resources.git_change_conflicting
import kubriko.creator.generated.resources.git_change_conflicting_description
import kubriko.creator.generated.resources.git_change_deleted
import kubriko.creator.generated.resources.git_change_deleted_description
import kubriko.creator.generated.resources.git_change_modified
import kubriko.creator.generated.resources.git_change_modified_description
import kubriko.creator.generated.resources.ic_actor_type
import kubriko.creator.generated.resources.ic_delete
import kubriko.creator.generated.resources.ic_file
import kubriko.creator.generated.resources.ic_open_in_new
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * One change: how it changed (as git's A, M, D letters), and what changed, which a click opens unless there is nothing
 * left to open ([onOpen] is null). Discarding it is offered while the row is pointed at or has the focus, and in the
 * row's menu.
 */
@Composable
internal fun ChangeRow(
    entry: ChangeEntry,
    onOpen: (() -> Unit)?,
    onDiscard: () -> Unit,
) {
    val menu = rememberRightClickMenuState()
    val hover = rememberHoverRevealState()
    val name = if (entry.isBlockType) entry.title else entry.title.substringAfterLast('/')
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (onOpen == null) Modifier else Modifier.clickable(onClick = onOpen))
            .rightClickMenu(menu)
            .hoverReveal(hover)
            .heightIn(min = 28.dp)
            .padding(start = 12.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        KindLetter(entry.kind)
        Icon(
            modifier = Modifier.size(14.dp),
            painter = painterResource(if (entry.isBlockType) Res.drawable.ic_actor_type else Res.drawable.ic_file),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        WithTooltip(
            modifier = Modifier.weight(1f),
            label = entry.title.takeUnless { entry.isBlockType },
        ) {
            ChangedName(name = name, folder = entry.title.substringBeforeLast('/', missingDelimiterValue = "").takeUnless { entry.isBlockType })
        }
        IconActionButton(
            modifier = Modifier.revealedWhen(hover.isActive || menu.isOpen),
            icon = Res.drawable.ic_delete,
            label = stringResource(Res.string.action_discard_changes_to, name),
            onClick = onDiscard,
        )
    }
    RightClickMenu(
        state = menu,
        actions = listOfNotNull(
            onOpen?.let { ContextAction(label = stringResource(Res.string.action_open_change), icon = Res.drawable.ic_open_in_new, onClick = it) },
            ContextAction(label = stringResource(Res.string.action_discard_changes), icon = Res.drawable.ic_delete, isDestructive = true, onClick = onDiscard),
        ),
    )
}

@Composable
private fun KindLetter(kind: ChangeKind) {
    val description = stringResource(kind.description)
    WithTooltip(label = description) {
        Text(
            modifier = Modifier.width(12.dp).clearAndSetSemantics { contentDescription = description },
            text = stringResource(kind.letter),
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = kind.color(),
        )
    }
}

@Composable
private fun ChangedName(
    name: String,
    folder: String?,
) = Column(
    modifier = Modifier.fillMaxWidth().padding(vertical = 2.dp),
) {
    Text(
        text = name,
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    if (!folder.isNullOrEmpty()) {
        Text(
            text = folder,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

private val ChangeKind.letter
    get() = when (this) {
        ChangeKind.ADDED -> Res.string.git_change_added
        ChangeKind.MODIFIED -> Res.string.git_change_modified
        ChangeKind.DELETED -> Res.string.git_change_deleted
        ChangeKind.CONFLICTING -> Res.string.git_change_conflicting
    }

private val ChangeKind.description
    get() = when (this) {
        ChangeKind.ADDED -> Res.string.git_change_added_description
        ChangeKind.MODIFIED -> Res.string.git_change_modified_description
        ChangeKind.DELETED -> Res.string.git_change_deleted_description
        ChangeKind.CONFLICTING -> Res.string.git_change_conflicting_description
    }

@Composable
private fun ChangeKind.color(): Color = when (this) {
    ChangeKind.ADDED -> MaterialTheme.colorScheme.primary
    ChangeKind.MODIFIED -> MaterialTheme.colorScheme.tertiary
    ChangeKind.DELETED, ChangeKind.CONFLICTING -> MaterialTheme.colorScheme.error
}
