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

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.pandulapeter.kubrikoCreator.ui.keepInView
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/**
 * What a type's page adds to the [list] of the Blocks of the Event shown: which heading is open, and going from one Event to
 * another.
 */
@Stable
internal class TypePageState(val list: BlockListState) {
    /**
     * The key of the Event whose heading was clicked last, and shows its fields while that Event is shown.
     */
    var openHeading by mutableStateOf<Long?>(null)
        private set
    private var layout by mutableStateOf(TypePageLayout(emptyList()))
    private var events: List<PagedEvent> = emptyList()
    private var eventKeys: List<Long> = emptyList()
    private var shownIndex: Int? = null
    private var onEventSelected: (Long) -> Unit = {}

    val writing = PageWriting()

    /**
     * The text being pasted, which is shown as it was read before anything changes.
     */
    var pasted by mutableStateOf<PastedPage?>(null)
        private set

    /**
     * The Event last selected on the page itself, which is in view already.
     */
    private var selectedHere: Long? = null

    /**
     * Takes what the page shows now.
     */
    fun follow(layout: TypePageLayout, events: List<PagedEvent>, eventKeys: List<Long>, shownIndex: Int?, onEventSelected: (Long) -> Unit) {
        if (this.layout !== layout) this.layout = layout
        this.events = events
        this.eventKeys = eventKeys
        this.shownIndex = shownIndex
        this.onEventSelected = onEventSelected
        list.itemOf = { index -> shownIndex?.let { layout.rowOf(it, index) } ?: 0 }
        list.goPastEnd = ::goPastEnd
        list.writeAfter = ::writeAfter
        list.pasteText = { text, after -> paste(text, shownIndex?.let { PageWriting.Place(eventKeys[it], after) }) }
        writing.follow(events, eventKeys)
    }

    fun placeOf(gap: Int) = layout.placeOf(gap)

    /**
     * Makes the Event of [eventKey] the one shown.
     */
    fun show(eventKey: Long) {
        if (eventKeys.getOrNull(shownIndex ?: -1) == eventKey) return
        selectedHere = eventKey
        onEventSelected(eventKey)
    }

    fun onHeadingClicked(eventKey: Long) {
        val isOpen = openHeading == eventKey && eventKeys.getOrNull(shownIndex ?: -1) == eventKey
        openHeading = eventKey.takeIf { !isOpen }
        show(eventKey)
        list.onEmptySpaceClicked()
    }

    /**
     * Starts a line after the Block of [key] of the Event of [eventKey], or before its first Block without one.
     */
    fun write(eventKey: Long, key: Long?) {
        show(eventKey)
        list.closeOpened()
        writing.start(PageWriting.Place(eventKey, key))
    }

    /**
     * Goes on writing after the end Block of [endKey], out of the section it ends.
     */
    fun stepOut(eventKey: Long, endKey: Long) {
        writing.close()
        write(eventKey, endKey)
    }

    /**
     * Shows what [text] is read as at [place], or nowhere while the type has no Events.
     */
    fun paste(text: String, place: PageWriting.Place?) {
        writing.close()
        list.closeOpened()
        pasted = PastedPage(text, place)
    }

    fun closePasted() {
        pasted = null
        list.focus.take()
    }

    /**
     * The index of the Event [place] is in, and the gap among its Blocks, or null once the Event is gone.
     */
    fun find(place: PageWriting.Place): Pair<Int, Int>? {
        val eventIndex = eventKeys.indexOf(place.eventKey).takeIf { it >= 0 } ?: return null
        return eventIndex to place.gapIn(events[eventIndex])
    }

    private fun writeAfter(key: Long?): Boolean {
        val shown = shownIndex ?: return false
        if (events[shown].event.kotlinBody) return false
        write(eventKeys[shown], key ?: events[shown].keys.lastOrNull())
        return true
    }

    /**
     * Goes from the Event shown to the next one with Blocks, or the one before, at the end nearest to it.
     */
    private fun goPastEnd(isDown: Boolean): Boolean {
        val from = shownIndex ?: return false
        val to = (if (isDown) from + 1..events.lastIndex else from - 1 downTo 0).firstOrNull { events[it].keys.isNotEmpty() } ?: return false
        val blockIndex = if (isDown) 0 else events[to].keys.lastIndex
        show(eventKeys[to])
        list.goTo(events[to].keys[blockIndex], layout.rowOf(to, blockIndex))
        return true
    }

    /**
     * Scrolls to the Event of [shownKey] once it is selected elsewhere, to what [highlight] lights up, and to a Block just added.
     */
    @Composable
    fun ScrollingToWhatIsShown(listState: LazyListState, shownKey: Long?, highlight: ActorTypeHighlight?, addedBlock: AddedBlock?) {
        LaunchedEffect(shownKey) {
            if (shownKey != null && shownKey != selectedHere && eventKeys.indexOf(shownKey) != highlight?.eventIndex) {
                eventKeys.indexOf(shownKey).takeIf { it >= 0 }?.let { listState.animateScrollToItem(layout.headingOf(it)) }
            }
            selectedHere = null
        }
        LaunchedEffect(highlight?.key) {
            val eventIndex = highlight?.eventIndex ?: return@LaunchedEffect
            val blockIndex = highlight.blockIndex
            listState.show { if (blockIndex != null) layout.rowOfOrNull(eventIndex, blockIndex) else layout.headingOfOrNull(eventIndex) }
        }
        LaunchedEffect(addedBlock) {
            if (addedBlock != null && !addedBlock.isShown) {
                addedBlock.isShown = true
                listState.show { layout.rowOfOrNull(eventKeys.indexOf(addedBlock.eventKey), addedBlock.index) }
            }
        }
    }

    /**
     * Opens the heading of the Event of [key], whose name is about to be typed under it, and scrolls there.
     */
    @Composable
    fun OpeningWhatIsToBeNamed(listState: LazyListState, key: Long?) = LaunchedEffect(key) {
        if (key != null) {
            openHeading = key
            listState.show { layout.headingOfOrNull(eventKeys.indexOf(key)) }
        }
    }

    /**
     * Scrolls to [row] once there is one, waiting a moment for what a change just made adds.
     */
    private suspend fun LazyListState.show(row: () -> Int?) {
        val index = withTimeoutOrNull(ARRIVAL_TIMEOUT_IN_MILLISECONDS) { snapshotFlow { row()?.takeIf { it < layoutInfo.totalItemsCount } }.first { it != null } } ?: return
        keepInView(index)
    }

    private companion object {
        const val ARRIVAL_TIMEOUT_IN_MILLISECONDS = 1_000L
    }
}
