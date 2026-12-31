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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.listFocus
import com.pandulapeter.kubrikoCreator.ui.text
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorMotion
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_copy_event_as_text
import kubriko.creator.generated.resources.action_copy_page_as_text
import kubriko.creator.generated.resources.ic_copy
import kubriko.creator.generated.resources.ic_page
import kubriko.creator.generated.resources.page_no_events
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The whole type as a page: a heading for each Event and under it its Blocks as sentences, the one worked on opened into its
 * card. The Event shown ([shownIndex]) is the one its last click was in, or the one selected in the list, which it scrolls to.
 *
 * @param eventKeys The Events' keys, index by index, which [onEventSelected] is told.
 * @param keyToName The Event whose name is about to be typed, whose heading opens for it.
 * @param section The Event's own fields, under its heading while it is open.
 */
@Composable
internal fun TypePage(
    definition: BlockTypeDefinition,
    scope: BlockScope,
    eventKeys: List<Long>,
    shownIndex: Int?,
    onEventSelected: (key: Long) -> Unit,
    keyToName: Long?,
    actions: BlockTypeEditorActions,
    blockDrop: BlockEventDrop,
    highlight: ActorTypeHighlight?,
    addedBlock: AddedBlock?,
    lists: EditorLists,
    identity: Any,
    modifier: Modifier = Modifier,
    section: @Composable (EventDefinition, eventIndex: Int) -> Unit,
) = Column(
    modifier = modifier,
) {
    key(identity) {
        val listState = rememberLazyListState()
        val list = rememberBlockListState(listState, lists)
        lists.Blocks(list.focus)
        EditorNotes {
            ListNote(list.note, onDone = list::dismissNote)
            RefusedEditNotes(actions.refusedIn(EditorArea.BLOCKS), actions.name, actions.refusedEdits::dismiss)
        }
        val page = remember(list) { TypePageState(list) }
        page.pasted?.let { pasted ->
            val place = pasted.place?.let(page::find)
            PastedPageDialog(
                pasted = pasted,
                definition = definition,
                scope = scope,
                place = place,
                onAdded = { read -> actions.insertPage(place, read) },
                onDismiss = page::closePasted,
            )
        }
        if (definition.events.isEmpty()) {
            PageHint(Res.string.page_no_events, Modifier.padding(16.dp))
            PasteTextButton { page.paste(it, place = null) }
        } else {
            val layout = remember(definition.events) { TypePageLayout(definition.events) }
            val events = rememberPagedEvents(definition, scope, eventKeys)
            SideEffect {
                page.follow(layout, events, eventKeys, shownIndex, onEventSelected)
                val shown = shownIndex?.let(events::getOrNull)
                list.follow(shown?.event?.blocks.orEmpty(), shown?.keys.orEmpty(), shown?.nesting.orEmpty(), actions.rangeActions(shownIndex ?: 0), isDragging = blockDrop.dragState.dragged != null)
            }
            DisposableEffect(blockDrop, page) {
                blockDrop.placeOfGap = page::placeOf
                onDispose { blockDrop.placeOfGap = null }
            }
            page.ScrollingToWhatIsShown(listState, shownIndex?.let(eventKeys::getOrNull), highlight, addedBlock)
            page.OpeningWhatIsToBeNamed(listState, keyToName)
            val shownPaged = shownIndex?.let(events::getOrNull)
            val selected = remember(list, shownPaged) { derivedStateOf { shownPaged?.let { list.selection.rangeIn(it.keys, it.nesting) } } }
            val placeOfKeys = remember(list, shownPaged) { derivedStateOf { if (list.focus.isHeld && shownPaged != null) list.selection.placeIn(shownPaged.keys) else null } }
            val unselected = remember { mutableStateOf<IntRange?>(null) }
            val nowhere = remember { mutableStateOf<Int?>(null) }
            val gap = blockDrop.dragState.gap
            val dropGap = gap?.takeIf { layout.placeOf(it)?.let { place -> blockDrop.isTakenBy(place.eventIndex) } == true }
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .listFocus(list.focus, list::onKeyEvent)
                    .pointerInput(list) { detectTapGestures { list.onEmptySpaceClicked() } }
                    .lazyListDropTarget(blockDrop.dragState, listState, layout.rows.size, ROW_CONTENT_TYPE),
                state = listState,
                contentPadding = PaddingValues(start = 12.dp, end = 8.dp, bottom = 12.dp),
            ) {
                items(count = layout.rows.size, key = { keyOf(layout.rows[it], events, eventKeys) }, contentType = { ROW_CONTENT_TYPE }) { index ->
                    val row = layout.rows[index]
                    val paged = events[row.eventIndex]
                    val eventKey = eventKeys[row.eventIndex]
                    val isShown = row.eventIndex == shownIndex
                    Column(modifier = Modifier.animateItem()) {
                        if (index > 0) DropIndicator(isVisible = dropGap == index)
                        when (row) {
                            is TypePageLayout.Row.Heading -> PageHeading(
                                title = paged.title.text(),
                                event = paged.event,
                                isShown = isShown,
                                isOpen = isShown && page.openHeading == eventKey,
                                scope = scope,
                                changes = remember(actions, row.eventIndex) { actions.subjectChangesOf(row.eventIndex) },
                                onClick = { page.onHeadingClicked(eventKey) },
                                actions = listOf(
                                    ContextAction(stringResource(Res.string.action_copy_event_as_text), Res.drawable.ic_copy) { list.copyPlain(listOf(paged).asText()) },
                                    pasteTextAction { page.paste(it, PageWriting.Place(eventKey, paged.keys.lastOrNull())) },
                                    ContextAction(stringResource(Res.string.action_copy_page_as_text), Res.drawable.ic_page) { list.copyPlain(events.asText()) },
                                ),
                                flashKey = highlight?.key?.takeIf { highlight.eventIndex == row.eventIndex && highlight.blockIndex == null } ?: blockDrop.flashKeyOf(eventKey),
                                section = { section(paged.event, row.eventIndex) },
                            )
                            is TypePageLayout.Row.Empty -> if (paged.event.storySubject != null) EventWithoutBlocks(paged.event.type, Modifier.padding(start = 8.dp, bottom = 4.dp)) { actions.addBlock(row.eventIndex, it) }
                            is TypePageLayout.Row.Block -> PagedBlock(
                                paged = paged,
                                blockIndex = row.blockIndex,
                                page = page,
                                eventKey = eventKey,
                                selection = rememberSelection(list, row.blockIndex, if (isShown) selected else unselected, if (isShown) placeOfKeys else nowhere),
                                selected = if (isShown) selected.value else null,
                                isShown = isShown,
                                dragState = blockDrop.dragState,
                                eventIndex = row.eventIndex,
                                actions = actions,
                                highlightKey = highlight?.key?.takeIf { highlight.eventIndex == row.eventIndex && highlight.blockIndex == row.blockIndex },
                            )
                        }
                        if (!paged.event.kotlinBody) {
                            WritingAfterRow(row, page, paged, eventKey, isShown, scope, onWritten = { gap, blocks, written -> actions.insertWritten(row.eventIndex, gap, blocks, written) })
                        }
                        if (index == layout.rows.lastIndex) DropIndicator(isVisible = dropGap == layout.rows.size)
                    }
                }
            }
        }
    }
}

/**
 * The line being written after [row], or at the end of an Event that is shown or empty, where one can be started.
 */
@Composable
private fun WritingAfterRow(
    row: TypePageLayout.Row,
    page: TypePageState,
    paged: PagedEvent,
    eventKey: Long,
    isShown: Boolean,
    scope: BlockScope,
    onWritten: (gap: Int, List<BlockDefinition>, List<EventDefinition>) -> Rejection?,
) {
    val gap = when (row) {
        is TypePageLayout.Row.Heading -> if (paged.keys.isEmpty()) return else 0
        is TypePageLayout.Row.Empty -> 0
        is TypePageLayout.Row.Block -> row.blockIndex + 1
    }
    val place = page.writing.place
    if (place != null && page.writing.gapIn(paged, eventKey) == gap) {
        PageWritingLine(page, place, paged, gap, scope, onWritten = { blocks, events -> onWritten(gap, blocks, events) })
    } else if (gap == paged.keys.size && (isShown || gap == 0)) {
        PageWritingPrompt(onClick = { page.write(eventKey, paged.keys.lastOrNull()) })
    }
}

/**
 * The Block at [blockIndex] of [paged], the Event at [eventIndex]: its sentence, or while it is worked on, its card.
 */
@Composable
private fun PagedBlock(
    paged: PagedEvent,
    blockIndex: Int,
    page: TypePageState,
    eventKey: Long,
    selection: BlockRowSelection,
    selected: IntRange?,
    isShown: Boolean,
    dragState: BlockDragState,
    eventIndex: Int,
    actions: BlockTypeEditorActions,
    highlightKey: Any?,
) {
    val list = page.list
    val key = paged.keys[blockIndex]
    val block = paged.event.blocks[blockIndex]
    val nesting = paged.nesting[blockIndex]
    val row = rememberRow(list, key, onMenuOpened = { page.show(eventKey) })
    val onClick = { isExtending: Boolean ->
        page.show(eventKey)
        list.onClicked(key, isExtending)
    }
    val run = (if (selection.isSelected) selected else null) ?: paged.nesting.closedRange(blockIndex, blockIndex)
    val rangeActions = remember(actions, eventIndex) { actions.rangeActions(eventIndex) }
    val rowActions = blockRowActions(
        blocks = paged.event.blocks,
        pasteProblem = list.pasteProblem,
        run = run,
        onWritingAfter = { page.write(eventKey, paged.keys[run.last]) }.takeIf { !paged.event.kotlinBody },
        onCopiedAsText = { list.copyPlain(paged.asText(run)) },
        turning = calledWordActions(block, paged.scopes[blockIndex]) + blockTurningActions(paged.event.blocks, paged.scopes, blockIndex, run, key, rangeActions, row.menu.isOpen, list),
        onChosen = { shortcut -> list.onChosen(key, shortcut) },
    )
    val flashKey = highlightKey ?: key.takeIf(paged.isRecentlyAdded)
    Column(modifier = Modifier.onKeyEvent { list.onKeyEventInRow(key, it) }.animateContentSize(CreatorMotion.short())) {
        if (isShown && list.openedKey == key) {
            BlockRow(
                block = block,
                nesting = nesting,
                scope = paged.scopes[blockIndex],
                index = blockIndex,
                dragState = dragState,
                onBlockChange = { actions.editBlock(eventIndex, blockIndex, it) },
                onRemove = { list.onRemoveOnly(key) },
                row = row,
                selection = selection,
                onClick = onClick,
                actions = rowActions,
                flashKey = flashKey,
                endedSection = paged.endedSections[blockIndex],
                onCodeLeft = { actions.keepBlockCode(eventIndex, blockIndex, it) },
            )
        } else {
            PageLine(
                sentence = paged.sentences[blockIndex].text(),
                block = block,
                nesting = nesting,
                scope = paged.scopes[blockIndex],
                number = paged.ruleNumbers[blockIndex],
                isDragged = isShown && (dragState.dragged as? DraggedBlock.Existing)?.index == blockIndex,
                dragState = dragState,
                onDragged = {
                    page.show(eventKey)
                    DraggedBlock.Existing(blockIndex, block)
                },
                row = row,
                selection = selection,
                onClick = onClick,
                actions = rowActions,
                flashKey = flashKey,
            )
        }
    }
}

private fun keyOf(row: TypePageLayout.Row, events: List<PagedEvent>, eventKeys: List<Long>): Any = when (row) {
    is TypePageLayout.Row.Heading -> "heading-${eventKeys[row.eventIndex]}"
    is TypePageLayout.Row.Empty -> "empty-${eventKeys[row.eventIndex]}"
    is TypePageLayout.Row.Block -> events[row.eventIndex].keys[row.blockIndex]
}

@Composable
private fun PageHint(text: StringResource, modifier: Modifier = Modifier) = Text(
    modifier = modifier,
    text = stringResource(text),
    style = MaterialTheme.typography.bodyMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

private const val ROW_CONTENT_TYPE = "row"
