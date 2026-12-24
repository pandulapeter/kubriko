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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.RowActionsButton
import com.pandulapeter.kubrikoCreator.ui.components.flashBackground
import com.pandulapeter.kubrikoCreator.ui.components.hoverReveal
import com.pandulapeter.kubrikoCreator.ui.components.rememberHoverRevealState
import com.pandulapeter.kubrikoCreator.ui.components.revealedWhen
import com.pandulapeter.kubrikoCreator.ui.components.rightClickMenu
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_more_options
import kubriko.creator.generated.resources.page_rule_number
import org.jetbrains.compose.resources.stringResource

/**
 * One Block of a type's page, as its [sentence], indented by the sections it is in.
 *
 * @param number Which rule of its group starts with it, if one does.
 * @param onDragged What is dragged when it is, which can be done from anywhere on it.
 * @param onClick Called when it is clicked, with whether Shift was held.
 */
@Composable
internal fun PageLine(
    sentence: String,
    block: BlockDefinition,
    nesting: BlockNesting,
    scope: BlockScope,
    number: Int?,
    isDragged: Boolean,
    dragState: BlockDragState,
    onDragged: () -> DraggedBlock,
    row: BlockListState.Row,
    selection: BlockRowSelection,
    onClick: (isShiftPressed: Boolean) -> Unit,
    actions: List<ContextAction>,
    flashKey: Any?,
    modifier: Modifier = Modifier,
) {
    val hover = rememberHoverRevealState()
    row.hasFields = false
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = pageIndent(nesting.depth))
            .alpha(if (isDragged) 0.4f else 1f)
            .clip(MaterialTheme.shapes.small)
            .selectedAs(selection)
            .clickedAround(onClick)
            .listDragSource(dragState, onDragged)
            .then(if (hover.isActive && !selection.isSelected) Modifier.background(MaterialTheme.colorScheme.surfaceContainer) else Modifier)
            .flashBackground(flashKey, blockAccent(block, emptyList()).color)
            .hoverReveal(hover)
            .rightClickMenu(row.menu)
            .padding(start = 8.dp),
    ) {
        Row(
            modifier = Modifier.heightIn(min = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (number != null) {
                Text(
                    modifier = Modifier.width(24.dp),
                    text = stringResource(Res.string.page_rule_number, number),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.End,
                )
            }
            Text(
                modifier = Modifier.weight(1f).padding(vertical = 4.dp),
                text = sentence,
                style = MaterialTheme.typography.bodyMedium,
                color = if (block == BlockDefinition.End) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                maxLines = MAXIMUM_LINES,
                overflow = TextOverflow.Ellipsis,
            )
            RowActionsButton(
                modifier = Modifier.revealedWhen(hover.isActive || row.menu.isOpen || selection.isAtKeys),
                menu = row.menu,
                actions = actions,
                label = Res.string.action_more_options,
            )
        }
        BlockProblems(block, nesting, scope, Modifier.padding(bottom = 4.dp))
    }
}

/**
 * How far to the right a line in [depth] sections starts.
 */
internal fun pageIndent(depth: Int): Dp = (depth * 24).dp

/**
 * How many lines a sentence takes before it is cut: only one holding a long text or code, which its fields show in full.
 */
private const val MAXIMUM_LINES = 4
