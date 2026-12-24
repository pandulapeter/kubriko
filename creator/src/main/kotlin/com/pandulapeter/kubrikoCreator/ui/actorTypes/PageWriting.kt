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

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pandulapeter.kubrikoCreator.commands.Rejection

/**
 * The line being written on a type's page: where it is, what is typed, and why it couldn't be made what it was last asked to be.
 */
@Stable
internal class PageWriting {

    /**
     * After the Block of [afterKey] of the Event of [eventKey], or before its first one without it.
     */
    data class Place(val eventKey: Long, val afterKey: Long?) {
        /**
         * Where among [paged]'s Blocks it is: at the end once the Block it was after is gone.
         */
        fun gapIn(paged: PagedEvent): Int {
            val after = afterKey ?: return 0
            return paged.keys.indexOf(after).let { if (it < 0) paged.keys.size else it + 1 }
        }
    }

    var place by mutableStateOf<Place?>(null)
        private set
    var text by mutableStateOf(TextFieldState())
        private set
    var problem by mutableStateOf<Rejection?>(null)

    /**
     * Whether the line takes the focus as soon as it shows, which it does once wherever it goes, and not as it is scrolled back.
     */
    var isTakingFocus by mutableStateOf(false)
        private set

    /**
     * The Blocks of the Event before one was added at the gap, after which the line goes on once it is there.
     */
    private var expected: Pair<List<Long>, Int>? = null

    fun start(place: Place) {
        if (this.place == null || text.text.isBlank()) clear()
        this.place = place
        isTakingFocus = true
    }

    fun close() {
        place = null
        clear()
    }

    /**
     * Goes on with an empty line after the Block just asked for at [gap] of an Event whose Blocks have [keys] until then.
     */
    fun goOnAfter(keys: List<Long>, gap: Int) {
        expected = keys to gap
        clear()
    }

    fun onFocused() {
        isTakingFocus = false
    }

    /**
     * Leaves the line that was at [place] as the focus does, unless something is written in it, or it is going elsewhere.
     */
    fun onFocusLost(place: Place) {
        if (this.place == place && !isTakingFocus && expected == null && text.text.isBlank()) close()
    }

    /**
     * Takes what [events] keyed [eventKeys] are now.
     */
    fun follow(events: List<PagedEvent>, eventKeys: List<Long>) {
        val place = place ?: return
        val keys = events.getOrNull(eventKeys.indexOf(place.eventKey))?.keys ?: return close()
        val (before, gap) = expected ?: return
        if (keys == before) return
        expected = null
        keys.getOrNull(gap)?.takeIf { it !in before }?.let { start(Place(place.eventKey, it)) }
    }

    /**
     * Where among [paged]'s Blocks, the Event of [eventKey]'s, the line is, or null if it isn't there.
     */
    fun gapIn(paged: PagedEvent, eventKey: Long): Int? = place?.takeIf { it.eventKey == eventKey }?.gapIn(paged)

    private fun clear() {
        text = TextFieldState()
        problem = null
    }
}
