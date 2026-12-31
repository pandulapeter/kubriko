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

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.actorTypes.BlockTypeEditorColumns.Folded
import com.pandulapeter.kubrikoCreator.ui.rememberMovable
import com.pandulapeter.kubrikoCreator.ui.reportingUserInput
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorMotion
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.block_palette
import kubriko.creator.generated.resources.type_editor_details
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The type editor's columns as [columns] arranges them: side by side when there is room, otherwise with the [details]
 * (and then the [palette]) as tabs beside the [events], so the selected Event's [blocks] always keep theirs. What folds shows
 * the tab of the column worked in last, so that what is being typed there, or a dialog open over it, stays. The tab
 * shown is kept per type ([identity]), and the Events' tab reads [eventsTitle], as their list does. The project's own
 * custom Blocks have no [details] (null).
 *
 * @param highlight What is lit up in the type, whose Property is in the [details].
 */
@Composable
internal fun BlockTypeEditorBody(
    columns: BlockTypeEditorColumns,
    identity: Any,
    eventsTitle: StringResource,
    details: (@Composable (Modifier) -> Unit)?,
    events: @Composable (Modifier) -> Unit,
    blocks: @Composable (Modifier) -> Unit,
    palette: @Composable (Modifier) -> Unit,
    highlight: ActorTypeHighlight?,
    modifier: Modifier = Modifier,
) = Row(
    modifier = modifier,
) {
    val isTabbed = columns.folded != Folded.NONE && (details != null || columns.folded != Folded.DETAILS)
    val workedIn = remember(identity) { WorkedIn() }
    var selected by remember(identity, isTabbed, columns.folded) { mutableStateOf(workedIn.tab) }
    LaunchedEffect(identity, highlight?.key) {
        if (highlight?.property != null) {
            workedIn.tab = EditorTab.DETAILS
            selected = EditorTab.DETAILS
        }
    }
    val movableDetails = details?.let { rememberMovable { columnModifier -> it(columnModifier.reportingUserInput { workedIn.tab = EditorTab.DETAILS }) } }
    val movableEvents = rememberMovable { columnModifier -> events(columnModifier.reportingUserInput { workedIn.tab = EditorTab.EVENTS }) }
    val movablePalette = rememberMovable { columnModifier -> palette(columnModifier.reportingUserInput { workedIn.tab = EditorTab.PALETTE }) }
    if (isTabbed) {
        TabbedColumn(
            modifier = Modifier.width(columns.events).fillMaxHeight(),
            eventsTitle = eventsTitle,
            selected = selected,
            onSelected = {
                workedIn.tab = it
                selected = it
            },
            tabs = EditorTab.entries.filter { tab -> (tab != EditorTab.PALETTE || columns.folded != Folded.DETAILS) && (tab != EditorTab.DETAILS || details != null) },
        ) { tab, tabModifier ->
            when (tab) {
                EditorTab.EVENTS -> movableEvents(tabModifier)
                EditorTab.DETAILS -> movableDetails?.invoke(tabModifier)
                EditorTab.PALETTE -> movablePalette(tabModifier)
            }
        }
    } else {
        movableDetails?.let {
            it(Modifier.width(columns.properties).fillMaxHeight())
            VerticalDivider()
        }
        movableEvents(Modifier.width(columns.events).fillMaxHeight())
    }
    VerticalDivider()
    blocks(Modifier.weight(1f).fillMaxHeight().reportingUserInput { workedIn.tab = if (isTabbed) selected else EditorTab.EVENTS })
    if (columns.folded != Folded.DETAILS_AND_PALETTE) {
        VerticalDivider()
        movablePalette(Modifier.width(columns.palette).fillMaxHeight())
    }
}

private enum class EditorTab(val title: StringResource?) {
    EVENTS(null),
    DETAILS(Res.string.type_editor_details),
    PALETTE(Res.string.block_palette),
}

/**
 * The [tab] of the column a key or a pointer button was pressed in last, the Events' for that of the Blocks.
 */
private class WorkedIn(var tab: EditorTab = EditorTab.EVENTS)

@Composable
private fun TabbedColumn(
    eventsTitle: StringResource,
    tabs: List<EditorTab>,
    selected: EditorTab,
    onSelected: (EditorTab) -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (EditorTab, Modifier) -> Unit,
) = Column(
    modifier = modifier,
) {
    val shown = selected.takeIf { it in tabs } ?: EditorTab.EVENTS
    Row(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 6.dp),
    ) {
        tabs.forEach { tab ->
            EditorTabButton(
                title = stringResource(tab.title ?: eventsTitle),
                isSelected = tab == shown,
                onClick = { onSelected(tab) },
            )
        }
    }
    HorizontalDivider()
    AnimatedContent(
        modifier = Modifier.fillMaxWidth().weight(1f),
        targetState = shown,
        transitionSpec = { fadeIn(CreatorMotion.medium()) togetherWith fadeOut(CreatorMotion.short()) },
    ) { tab ->
        content(tab, Modifier.fillMaxSize())
    }
}

@Composable
private fun RowScope.EditorTabButton(
    title: String,
    isSelected: Boolean,
    onClick: () -> Unit,
) = Box(
    modifier = Modifier
        .weight(1f)
        .height(36.dp)
        .selectable(selected = isSelected, role = Role.Tab, onClick = onClick),
    contentAlignment = Alignment.Center,
) {
    val color by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = CreatorMotion.short(),
    )
    val indicator by animateColorAsState(
        targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
        animationSpec = CreatorMotion.short(),
    )
    Text(
        text = title,
        style = MaterialTheme.typography.labelLarge,
        color = color,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
    Box(
        modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(horizontal = 12.dp).height(2.dp).background(indicator, MaterialTheme.shapes.extraSmall),
    )
}
