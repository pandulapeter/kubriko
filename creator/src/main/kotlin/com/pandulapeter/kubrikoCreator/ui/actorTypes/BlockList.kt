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
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.scopesOf
import com.pandulapeter.kubrikoCreator.ui.ListShortcut
import com.pandulapeter.kubrikoCreator.ui.components.ListItemKeys
import com.pandulapeter.kubrikoCreator.ui.components.RowActionsButton
import com.pandulapeter.kubrikoCreator.ui.components.hoverReveal
import com.pandulapeter.kubrikoCreator.ui.components.rememberHoverRevealState
import com.pandulapeter.kubrikoCreator.ui.components.revealedWhen
import com.pandulapeter.kubrikoCreator.ui.components.rightClickMenu
import com.pandulapeter.kubrikoCreator.ui.emptyListDescription
import com.pandulapeter.kubrikoCreator.ui.keepInView
import com.pandulapeter.kubrikoCreator.ui.listFocus
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_more_options
import kubriko.creator.generated.resources.blocks_empty_description
import org.jetbrains.compose.resources.stringResource

/**
 * The Event's own fields ([section]) and, under them in the same list, its Blocks, composed only while they are near the
 * screen, as drop targets for [dragState]. Moves animate, and new Blocks flash, followed by [ListItemKeys]. A Block just
 * added or lit up by [highlight] is scrolled into view.
 *
 * @param list The selection of its Blocks, and what the keys do to them while the list holds the focus.
 * @param noBlocks What an Event without Blocks says.
 */
@Composable
internal fun BlockList(
    blocks: List<BlockDefinition>,
    listState: LazyListState,
    list: BlockListState,
    scope: BlockScope,
    dragState: BlockDragState,
    onBlockChange: (blockIndex: Int, BlockDefinition) -> Unit,
    onCodeLeft: (blockIndex: Int, String) -> Unit,
    rangeActions: BlockRangeActions,
    highlight: ActorTypeHighlight?,
    addedBlock: AddedBlock?,
    section: @Composable () -> Unit,
    noBlocks: @Composable () -> Unit,
) {
    val blockCount by rememberUpdatedState(blocks.size)
    LaunchedEffect(addedBlock) {
        if (addedBlock != null && !addedBlock.isShown) {
            addedBlock.isShown = true
            listState.showBlock(addedBlock.index) { blockCount }
        }
    }
    LaunchedEffect(highlight?.key) {
        highlight?.blockIndex?.let { index -> listState.showBlock(index) { blockCount } }
    }
    val itemKeys = remember { ListItemKeys<BlockDefinition>() }
    val keys = remember(itemKeys, blocks) { itemKeys.update(blocks) }
    val isDragging = dragState.dragged != null
    val draggedKey = rememberDraggedKey((dragState.dragged as? DraggedBlock.Existing)?.index, keys)
    val gap = dragState.gap
    val nesting = remember(blocks) { BlockNesting.of(blocks).first }
    val endedSections = remember(blocks, nesting) { endedSectionsOf(blocks, nesting) }
    val scopes = remember(scope, blocks) { scope.scopesOf(blocks) }
    val selected = remember(list, keys, nesting) { derivedStateOf { list.selection.rangeIn(keys, nesting) } }
    val placeOfKeys = remember(list, keys) { derivedStateOf { if (list.focus.isHeld) list.selection.placeIn(keys) else null } }
    SideEffect { list.follow(blocks, keys, nesting, rangeActions, isDragging) }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .emptyListDescription(if (blocks.isEmpty()) stringResource(Res.string.blocks_empty_description) else null)
            .listFocus(list.focus, list::onKeyEvent)
            .pointerInput(list) { detectTapGestures { list.onEmptySpaceClicked() } }
            .lazyListDropTarget(dragState, listState, blocks.size, BLOCK_CONTENT_TYPE, ITEMS_ABOVE_BLOCKS),
        state = listState,
        contentPadding = PaddingValues(bottom = 6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        item(key = SECTION_KEY) {
            Column(modifier = Modifier.padding(bottom = 2.dp)) {
                section()
                HorizontalDivider()
            }
        }
        if (blocks.isEmpty()) {
            item(key = EMPTY_KEY) { NoBlocks(list, noBlocks) }
        }
        items(count = blocks.size, key = { keys[it] }, contentType = { BLOCK_CONTENT_TYPE }) { index ->
            val key = keys[index]
            val row = rememberRow(list, key)
            val selection = rememberSelection(list, index, selected, placeOfKeys)
            val run = (if (selection.isSelected) selected.value else null) ?: nesting.closedRange(index, index)
            Column(
                modifier = Modifier.animateItem().zIndex(if (key == draggedKey) 1f else 0f).blockListPadding().onKeyEvent { list.onKeyEventInRow(key, it) },
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                DropIndicator(isVisible = gap == index)
                BlockRow(
                    block = blocks[index],
                    nesting = nesting[index],
                    scope = scopes[index],
                    index = index,
                    dragState = dragState,
                    onBlockChange = { onBlockChange(index, it) },
                    onRemove = { list.onRemoveOnly(key) },
                    row = row,
                    selection = selection,
                    onClick = { isExtending -> list.onClicked(key, isExtending) },
                    actions = blockRowActions(
                        blocks = blocks,
                        pasteProblem = list.pasteProblem,
                        run = run,
                        turning = calledWordActions(blocks[index], scopes[index]) + blockTurningActions(blocks, scopes, index, run, key, rangeActions, row.menu.isOpen, list),
                        onChosen = { shortcut -> list.onChosen(key, shortcut) },
                    ),
                    flashKey = highlight?.key?.takeIf { highlight.blockIndex == index } ?: key.takeIf(itemKeys::isRecentlyAdded),
                    endedSection = endedSections[index],
                    onCodeLeft = { onCodeLeft(index, it) },
                )
            }
        }
        item(key = END_KEY) {
            DropIndicator(isVisible = gap == blocks.size, modifier = Modifier.blockListPadding())
        }
    }
}

/**
 * What the keys reach in the row of the Block of [key], while it is composed; its menu, once open ([onMenuOpened]), selects the Block.
 */
@Composable
internal fun rememberRow(list: BlockListState, key: Long, onMenuOpened: () -> Unit = {}): BlockListState.Row {
    val row = remember(key) { BlockListState.Row() }
    DisposableEffect(list, key, row) {
        list.register(key, row)
        onDispose { list.unregister(key, row) }
    }
    val currentOnMenuOpened by rememberUpdatedState(onMenuOpened)
    LaunchedEffect(row.menu.isOpen) {
        if (row.menu.isOpen) {
            currentOnMenuOpened()
            list.whileMenuIsOpen(key)
        }
    }
    return row
}

/**
 * How the Block at [index] is [selected], which changes only for the rows it changes for.
 */
@Composable
internal fun rememberSelection(list: BlockListState, index: Int, selected: State<IntRange?>, placeOfKeys: State<Int?>): BlockRowSelection {
    val selection by remember(list, index, selected, placeOfKeys) {
        derivedStateOf {
            BlockRowSelection(
                isSelected = selected.value?.contains(index) == true,
                isListFocused = list.focus.isHeld,
                isAtKeys = placeOfKeys.value == index,
            )
        }
    }
    return selection
}

/**
 * What the [list] shows in an Event without Blocks ([content]), outlined while it holds the focus, with a menu to paste some.
 */
@Composable
private fun NoBlocks(list: BlockListState, content: @Composable () -> Unit) {
    val hover = rememberHoverRevealState()
    LaunchedEffect(list.emptyMenu.isOpen) { if (list.emptyMenu.isOpen) list.whileMenuIsOpen() }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .blockListPadding()
            .then(if (list.focus.isHeld) Modifier.border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small) else Modifier)
            .hoverReveal(hover)
            .rightClickMenu(list.emptyMenu)
            .padding(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(modifier = Modifier.weight(1f)) { content() }
        RowActionsButton(
            modifier = Modifier.revealedWhen(hover.isActive || list.emptyMenu.isOpen),
            menu = list.emptyMenu,
            actions = listOf(pasteAction(list.pasteProblem) { list.onChosen(ListShortcut.PASTE) }),
            label = Res.string.action_more_options,
        )
    }
}

/**
 * Scrolls the Block at [index] into view, waiting a moment for one just added, which the list of [blockCount] Blocks may
 * show only after the change that added it is known to be made.
 */
private suspend fun LazyListState.showBlock(index: Int, blockCount: () -> Int) {
    withTimeoutOrNull(BLOCK_ARRIVAL_TIMEOUT_IN_MILLISECONDS) {
        snapshotFlow { index < blockCount() && layoutInfo.totalItemsCount == ITEMS_ABOVE_BLOCKS + blockCount() + ITEMS_BELOW_BLOCKS }.first { it }
    }
    keepInView(ITEMS_ABOVE_BLOCKS + index)
}

private fun Modifier.blockListPadding() = padding(start = 12.dp, end = 8.dp)

private const val SECTION_KEY = "section"
private const val EMPTY_KEY = "empty"
private const val END_KEY = "end"
private const val BLOCK_CONTENT_TYPE = "block"

/**
 * How many items of the list come before its first Block.
 */
internal const val ITEMS_ABOVE_BLOCKS = 1
private const val ITEMS_BELOW_BLOCKS = 1
private const val BLOCK_ARRIVAL_TIMEOUT_IN_MILLISECONDS = 1_000L

/**
 * Where a dragged Block would land: a line between two Blocks.
 */
@Composable
internal fun DropIndicator(isVisible: Boolean, modifier: Modifier = Modifier) = Box(
    modifier = modifier
        .fillMaxWidth()
        .height(3.dp)
        .background(if (isVisible) MaterialTheme.colorScheme.primary else Color.Transparent, MaterialTheme.shapes.small),
)
