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

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorMotion
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.event_none_selected
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The Blocks of the selected Event, in the order they run, under a header that also chooses the Event's key, other
 * Actor type, Timer, state, or the custom Event it receives, or renames its routine.
 *
 * @param rangeActions What the keys and menus do to the Blocks selected.
 * @param listIdentity What the Blocks belong to (the type and the Event), so that a change of it starts over instead of
 *   animating from the Blocks shown before, and leaves behind a name being typed in the header or the section above.
 * @param addedBlock The last Block added from the palette, which the list scrolls to so that it is seen.
 * @param notes What came of what was asked for here before, above the Blocks, or above what stands in for them.
 * @param textPasting Shows what a pasted text is read as before it is added at a gap of the Event, or beside the others without one.
 *   Without it only copied Blocks can be pasted.
 * @param isToBeNamed Whether the name among the Event's own fields is about to be typed, so they have to be in view.
 * @param eventSection The Event's own fields, which scroll away with the Blocks, however many there are.
 * @param noBlocks What stands in for the Blocks while there are none.
 */
@Composable
internal fun EventBlocks(
    event: EventDefinition?,
    scope: BlockScope,
    changes: EventSubjectChanges,
    dragState: BlockDragState,
    onBlockChange: (blockIndex: Int, BlockDefinition) -> Unit,
    rangeActions: BlockRangeActions,
    modifier: Modifier = Modifier,
    onCodeLeft: (blockIndex: Int, String) -> Unit = { _, _ -> },
    highlight: ActorTypeHighlight? = null,
    listIdentity: Any? = null,
    addedBlock: AddedBlock? = null,
    lists: EditorLists = rememberEditorLists(),
    notes: @Composable () -> Unit = {},
    textPasting: (@Composable (text: String, gap: Int?, onDismiss: () -> Unit) -> Unit)? = null,
    isToBeNamed: Boolean = false,
    eventSection: @Composable (EventDefinition) -> Unit = {},
    noBlocks: @Composable (EventDefinition) -> Unit = {},
) = Column(
    modifier = modifier,
) {
    if (event == null) {
        EditorNotes(notes = notes)
        Text(
            modifier = Modifier.padding(16.dp),
            text = stringResource(Res.string.event_none_selected),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        if (textPasting != null) {
            var pastedText by remember { mutableStateOf<String?>(null) }
            PasteTextButton { pastedText = it }
            pastedText?.let { text -> textPasting(text, null) { pastedText = null } }
        }
        return@Column
    }
    key(listIdentity) {
        val listState = rememberLazyListState()
        val list = rememberBlockListState(listState, lists)
        if (textPasting != null) PastingText(list, canPaste = !event.kotlinBody, textPasting)
        lists.Blocks(list.focus)
        LaunchedEffect(isToBeNamed) { if (isToBeNamed) listState.scrollToItem(0) }
        Row(
            modifier = Modifier.fillMaxWidth().heightIn(min = 36.dp).padding(start = 12.dp, end = 4.dp),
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
                text = stringResource(event.type.title),
                style = MaterialTheme.typography.titleSmall,
            )
            EventSubjectFields(event, scope, changes)
        }
        val dividerColor by animateColorAsState(
            targetValue = if (listState.canScrollBackward) MaterialTheme.colorScheme.outlineVariant else Color.Transparent,
            animationSpec = CreatorMotion.short(),
        )
        HorizontalDivider(color = dividerColor)
        EditorNotes {
            ListNote(list.note, onDone = list::dismissNote)
            notes()
        }
        BlockList(
            blocks = event.blocks,
            listState = listState,
            list = list,
            scope = remember(scope, event) { scope.forEvent(event) },
            dragState = dragState,
            onBlockChange = onBlockChange,
            onCodeLeft = onCodeLeft,
            rangeActions = rangeActions,
            highlight = highlight,
            addedBlock = addedBlock,
            section = { eventSection(event) },
            noBlocks = { noBlocks(event) },
        )
    }
}

/**
 * Shows [textPasting] for a text pasted into [list] that is no copied Blocks, while it [canPaste], at the gap after the Block it was
 * pasted at, wherever that is by then.
 */
@Composable
private fun PastingText(list: BlockListState, canPaste: Boolean, textPasting: @Composable (text: String, gap: Int?, onDismiss: () -> Unit) -> Unit) {
    var pasted by remember { mutableStateOf<Pair<String, Long?>?>(null) }
    val onPasted = { text: String, after: Long? -> pasted = text to after }
    SideEffect { list.pasteText = onPasted.takeIf { canPaste } }
    pasted?.let { (text, after) ->
        textPasting(text, list.gapAfter(after)) {
            pasted = null
            list.focus.take()
        }
    }
}

/**
 * A Block just added at [index] of the Event of [eventKey]; a class rather than a data class, so another one added at the same
 * place is another one.
 */
internal class AddedBlock(val eventKey: Long, val index: Int) {
    /**
     * Whether the list has scrolled to it, which it does once, not each time its Event is shown again.
     */
    var isShown = false
}
