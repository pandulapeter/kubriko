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
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.indexWhere
import com.pandulapeter.kubrikoCreator.actors.indexWithOther
import com.pandulapeter.kubrikoCreator.actors.waitProblem
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlocks

/**
 * The palette of the Blocks the one of [events] at [eventIndex] (none while no Event is shown) can use, offering every custom
 * Block of [scope] but the one that Event is, which would run itself. A Block picked from it is added to that Event through
 * [actions], or, if only another of the type's Events ([addableEventTypes] are the ones it can have) or a With Actors section
 * takes it, there.
 *
 * @param eventKey What tells the Event shown from the others, so that an empty one points out how it gets its Blocks.
 * @param onBlockAdded Told the Event a Block went into and where in it.
 * @param onEventAdded Called when an Event was added for a Block, after the others and with the Block in it, the last
 *   `blockCount` of its Blocks being the Block and its end, if it has one.
 */
@Composable
internal fun EditorPalette(
    modifier: Modifier,
    events: List<EventDefinition>,
    eventIndex: Int?,
    eventKey: Any?,
    addableEventTypes: List<EventType>,
    scope: BlockScope,
    dragState: BlockDragState,
    state: PaletteState,
    actions: BlockTypeEditorActions,
    onBlockAdded: (eventIndex: Int, blockIndex: Int) -> Unit,
    onEventAdded: (blockCount: Int) -> Unit,
) {
    val event = eventIndex?.let(events::getOrNull)
    val (customBlocks, waitedFor) = remember(scope, event) {
        val callable = callableCustomBlocks(scope).filter { it.isBlock && (event == null || (!it.isCalledFrom(event) && scope.hasPlaceFor(it, event))) }
        if (event == null) callable to emptyList() else scope.forEvent(event).let { eventScope -> callable.partition(eventScope::canWaitFor) }
    }
    val hasOther = remember(scope, event) { event != null && scope.forEvent(event).indexWithOther(event.blocks) != null }
    val canWait = remember(scope, event) { event != null && scope.forEvent(event).waitProblem == null }
    val library = LocalMyBlocks.current?.library
    fun addTo(index: Int, block: BlockDefinition) {
        val gap = scope.gapFor(block, events[index], library ?: MyBlocks())
        actions.addBlock(index, block, gap) { onBlockAdded(index, gap ?: events[index].blocks.size) }
    }
    val (myBlocks, waitedForMyBlocks) = remember(scope, event, library) {
        if (event == null || library == null) emptyList<CallableCustomBlock>() to emptyList() else library.callableFrom(event, scope) to library.waitedForBy(event, scope)
    }
    BlockPalette(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerLow),
        eventType = event?.type,
        result = event?.result,
        typeKind = scope.kind,
        customBlocks = remember(customBlocks, myBlocks) { customBlocks + myBlocks },
        dragState = dragState,
        onBlockSelected = { block -> if (eventIndex != null) addTo(eventIndex, block) },
        state = state,
        takesTimers = scope.typeName != ProjectCustomBlocks.TYPE_NAME,
        hasOther = hasOther,
        canWait = canWait,
        sentences = event?.let { rememberTypedSentences(scope, it) },
        hasMyBlocks = scope.kind == BlockTypeKind.ACTOR && !library?.blocks.isNullOrEmpty(),
        unreadableMyBlocks = library?.unreadable.orEmpty().takeIf { scope.kind == BlockTypeKind.ACTOR }.orEmpty(),
        hintFlashKey = eventKey.takeIf { event?.blocks?.isEmpty() == true },
        eventKey = eventKey,
        elsewhere = {
            remember(scope, event, addableEventTypes, waitedForMyBlocks) {
                event?.let { blocksElsewhere(it.type, scope.kind, addableEventTypes, waitedFor + waitedForMyBlocks, it.result, hasOther, canWait, areThereActorTypes = scope.actorTypeNames.isNotEmpty()) } ?: BlocksElsewhere()
            }
        },
        onElsewhereSelected = { (found, place) ->
            when (place) {
                BlockPlace.AmongActors -> if (eventIndex != null && event != null) {
                    actions.addBlocks(eventIndex, listOf(BlockDefinition.WithActors(scope.likelyOther), found.block, BlockDefinition.End)) { onBlockAdded(eventIndex, event.blocks.size + 1) }
                }
                is BlockPlace.Event -> place.indexIn(events, scope, listOf(found.block))?.let { addTo(it, found.block) }
                    ?: found.block.withItsEnd().let { blocks -> actions.addEventWith(place.type, place.result, blocks) { onEventAdded(blocks.size) } }
            }
        },
    )
}

/**
 * The Actor type a new With Actors section is most likely about, which has to have one before a Block can be in it: another
 * than the type itself, if there is one.
 */
private val BlockScope.likelyOther get() = actorTypeNames.firstOrNull { it != typeName } ?: typeName

/**
 * Whether [event] has a place where the custom Block [callable] would be given the other Actor it needs, if it needs one.
 */
internal fun BlockScope.hasPlaceFor(callable: CallableCustomBlock, event: EventDefinition): Boolean =
    callable.signature.otherActorType == null || forEvent(event).indexWhere(event.blocks) { it.hasOtherFor(callable.signature) } != null
