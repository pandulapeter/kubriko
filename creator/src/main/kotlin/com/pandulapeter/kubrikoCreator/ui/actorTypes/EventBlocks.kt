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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.TimerNaming
import com.pandulapeter.kubrikoCreator.actors.scopesOf
import com.pandulapeter.kubrikoCreator.ui.LocalKotlinWordHistory
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import com.pandulapeter.kubrikoCreator.ui.keepInView
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorMotion
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.custom_event_choose
import kubriko.creator.generated.resources.event_blocks_empty
import kubriko.creator.generated.resources.event_none_selected
import kubriko.creator.generated.resources.event_while
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The Blocks of the selected Event, in the order they run, under a header that also chooses the Event's key, other
 * Actor type, Timer, state, or the custom Event it receives, or renames its routine.
 *
 * @param listIdentity What the Blocks belong to (the type and the Event), so that a change of it starts over instead of
 *   animating from the Blocks shown before, and leaves behind a name being typed in the header or the section above.
 * @param addedBlock The last Block added from the palette, which the list scrolls to so that it is seen.
 * @param eventSection The Event's own fields, which scroll away with the Blocks, however many there are.
 */
@Composable
internal fun EventBlocks(
    event: EventDefinition?,
    scope: BlockScope,
    onKeyChange: (KeyChoice) -> Unit,
    onTimerChange: (String) -> Unit,
    onTimerRename: (oldName: String, newName: String) -> Unit,
    onTimerDelete: (String) -> Unit,
    onRoutineRename: (oldName: String, newName: String) -> Unit,
    onStateChange: (String?) -> Unit,
    onOtherActorTypeChange: (String) -> Unit,
    onCustomEventChange: (String) -> Unit,
    dragState: BlockDragState,
    onBlockChange: (blockIndex: Int, BlockDefinition) -> Unit,
    onBlockMoved: (blockIndex: Int, gap: Int) -> Unit,
    onBlockDuplicated: (blockIndex: Int) -> Unit,
    onBlockRemoved: (blockIndex: Int) -> Unit,
    modifier: Modifier = Modifier,
    highlight: ActorTypeHighlight? = null,
    listIdentity: Any? = null,
    addedBlock: AddedBlock? = null,
    eventSection: @Composable (EventDefinition) -> Unit = {},
) = Column(
    modifier = modifier,
) {
    if (event == null) {
        Text(
            modifier = Modifier.padding(16.dp),
            text = stringResource(Res.string.event_none_selected),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        return@Column
    }
    key(listIdentity) {
        val listState = rememberLazyListState()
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
            when (event.type) {
                EventType.KEY_PRESSED, EventType.KEY_RELEASED, EventType.KEY_HELD -> KeyChoiceButton(
                    key = event.key ?: KeyChoice.SPACE,
                    onSelected = onKeyChange,
                )
                EventType.TIMER_FINISHED -> (event.timer ?: TimerNaming.DEFAULT_NAME).let { timer ->
                    TimerChoice(
                        timer = timer,
                        timerNames = scope.timerNames,
                        onSelected = onTimerChange,
                        onRename = { onTimerRename(timer, it) },
                        onDelete = { onTimerDelete(timer) },
                    )
                }
                EventType.COLLISION, EventType.ACTOR_ADDED, EventType.ACTOR_REMOVED -> ActorTypeChoice(
                    actorType = event.otherActorType.orEmpty(),
                    actorTypeNames = scope.actorTypeNames,
                    onSelected = onOtherActorTypeChange,
                )
                EventType.CUSTOM_EVENT -> CustomEventChoice(event.customEvent.orEmpty(), scope.customEvents.keys.sorted(), scope.kotlinEvents, onCustomEventChange)
                EventType.STATE_STARTED, EventType.STATE_ENDED, EventType.STATE_ROUTINE -> StateChoice(event.state.orEmpty(), scope.stateNames, onStateChange)
                EventType.ROUTINE -> event.routine.orEmpty().let { routine -> RoutineName(routine, scope.routineNames, scope.typeName, onRename = { onRoutineRename(routine, it) }) }
                else -> Unit
            }
            if (event.type.canBeLimitedToState && (scope.stateNames.isNotEmpty() || event.state != null)) {
                Text(
                    text = stringResource(Res.string.event_while),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                StateChoice(event.state.orEmpty(), scope.stateNames, { onStateChange(it.ifEmpty { null }) }, isEveryStateOffered = true)
            }
        }
        val dividerColor by animateColorAsState(
            targetValue = if (listState.canScrollBackward) MaterialTheme.colorScheme.outlineVariant else Color.Transparent,
            animationSpec = CreatorMotion.short(),
        )
        HorizontalDivider(color = dividerColor)
        BlockList(
            blocks = event.blocks,
            listState = listState,
            scope = remember(scope, event) { scope.forEvent(event) },
            dragState = dragState,
            onBlockChange = onBlockChange,
            onBlockMoved = onBlockMoved,
            onBlockDuplicated = onBlockDuplicated,
            onBlockRemoved = onBlockRemoved,
            highlight = highlight,
            addedBlock = addedBlock,
            section = { eventSection(event) },
        )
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

/**
 * The Event's own fields ([section]) and, under them in the same list, its Blocks, composed only while they are near the
 * screen, as drop targets for [dragState]. Moves animate, and new Blocks flash, followed by [ListItemKeys]. A Block just
 * added or lit up by [highlight] is scrolled into view.
 */
@Composable
private fun BlockList(
    blocks: List<BlockDefinition>,
    listState: LazyListState,
    scope: BlockScope,
    dragState: BlockDragState,
    onBlockChange: (blockIndex: Int, BlockDefinition) -> Unit,
    onBlockMoved: (blockIndex: Int, gap: Int) -> Unit,
    onBlockDuplicated: (blockIndex: Int) -> Unit,
    onBlockRemoved: (blockIndex: Int) -> Unit,
    highlight: ActorTypeHighlight?,
    addedBlock: AddedBlock?,
    section: @Composable () -> Unit,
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
    val draggedKey = rememberDraggedKey((dragState.dragged as? DraggedBlock.Existing)?.index, keys)
    val gap = dragState.gap
    val nesting = remember(blocks) { BlockNesting.of(blocks).first }
    val endedSections = remember(blocks, nesting) { endedSectionsOf(blocks, nesting) }
    val scopes = remember(scope, blocks) { scope.scopesOf(blocks) }
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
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
            item(key = EMPTY_KEY) {
                Text(
                    modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 4.dp, bottom = 4.dp),
                    text = stringResource(Res.string.event_blocks_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        items(count = blocks.size, key = { keys[it] }, contentType = { BLOCK_CONTENT_TYPE }) { index ->
            Column(
                modifier = Modifier.animateItem().zIndex(if (keys[index] == draggedKey) 1f else 0f).blockListPadding(),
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
                    onRemove = { onBlockRemoved(index) },
                    actions = blockRowActions(
                        index = index,
                        count = blocks.size,
                        role = nesting[index].role,
                        onMove = { gap -> onBlockMoved(index, gap) },
                        onDuplicate = { onBlockDuplicated(index) },
                        onRemove = { onBlockRemoved(index) },
                    ),
                    flashKey = highlight?.key?.takeIf { highlight.blockIndex == index } ?: keys[index].takeIf(itemKeys::isRecentlyAdded),
                    endedSection = endedSections[index],
                )
            }
        }
        item(key = END_KEY) {
            DropIndicator(isVisible = gap == blocks.size, modifier = Modifier.blockListPadding())
        }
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
private const val ITEMS_ABOVE_BLOCKS = 1
private const val ITEMS_BELOW_BLOCKS = 1
private const val BLOCK_ARRIVAL_TIMEOUT_IN_MILLISECONDS = 1_000L

/**
 * Where a dragged Block would land: a line between two Blocks.
 */
@Composable
private fun DropIndicator(isVisible: Boolean, modifier: Modifier = Modifier) = Box(
    modifier = modifier
        .fillMaxWidth()
        .height(3.dp)
        .background(if (isVisible) MaterialTheme.colorScheme.primary else Color.Transparent, MaterialTheme.shapes.small),
)

/**
 * Which of the project's custom Events [customEvents], or of the hand-written parent's [kotlinEvents], an Event receives.
 */
@Composable
private fun CustomEventChoice(
    customEvent: String,
    customEvents: List<String>,
    kotlinEvents: List<KotlinWord>,
    onSelected: (String) -> Unit,
) {
    val titles = customEvents.associateWith { it } + kotlinEvents.associate { it.qualifiedName to it.title }
    SearchableChoiceButton(
        label = when {
            isMissingChoice(customEvent, titles.keys.toList()) -> missingChoiceLabel(LocalKotlinWordHistory.current.sentenceOf(customEvent) ?: customEvent)
            else -> titles[customEvent] ?: stringResource(Res.string.custom_event_choose)
        },
        options = titles.keys.toList(),
        optionText = { titles.getValue(it) },
        onSelected = onSelected,
        isMissing = isMissingChoice(customEvent, titles.keys.toList()),
    )
}
