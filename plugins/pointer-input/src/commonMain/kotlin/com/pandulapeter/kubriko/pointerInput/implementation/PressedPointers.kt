/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.pointerInput.implementation

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerId
import com.pandulapeter.kubriko.pointerInput.PointerButtonSet
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.getAndUpdate
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlin.concurrent.Volatile

/**
 * The pressed pointers, each holding at least one button. Changed on the main thread while the game may tick on another
 * one, so everything is one immutable [State], only replaced as a whole. Only a move, of which there can be many between
 * two ticks, is written in place, and published by the next tick.
 */
internal class PressedPointers {

    /**
     * @param positions Where the pointers were at the latest tick, or at their press since then.
     * @param postponed The pointers to release unless they come back, with the number of ticks left until then.
     * @param tappedPositions The pointers pressed since the previous tick and where, so that one released before the next
     * tick is still reported by it.
     * @param tappedButtons The same for buttons, also those pressed while others were held.
     * @param reportedPositions The tapped pointers the running tick reports.
     * @param reportedButtons The tapped buttons the running tick reports.
     */
    private class State(
        val pointers: PersistentMap<PointerId, PressedPointer> = persistentMapOf(),
        val positions: PersistentMap<PointerId, Offset> = persistentMapOf(),
        val postponed: PersistentMap<PointerId, Int> = persistentMapOf(),
        val tappedPositions: PersistentMap<PointerId, Offset> = persistentMapOf(),
        val tappedButtons: PersistentMap<PointerId, PointerButtonSet> = persistentMapOf(),
        val reportedPositions: PersistentMap<PointerId, Offset> = persistentMapOf(),
        val reportedButtons: PersistentMap<PointerId, PointerButtonSet> = persistentMapOf(),
    ) {
        fun copy(
            pointers: PersistentMap<PointerId, PressedPointer> = this.pointers,
            positions: PersistentMap<PointerId, Offset> = this.positions,
            postponed: PersistentMap<PointerId, Int> = this.postponed,
            tappedPositions: PersistentMap<PointerId, Offset> = this.tappedPositions,
            tappedButtons: PersistentMap<PointerId, PointerButtonSet> = this.tappedButtons,
            reportedPositions: PersistentMap<PointerId, Offset> = this.reportedPositions,
            reportedButtons: PersistentMap<PointerId, PointerButtonSet> = this.reportedButtons,
        ) = State(pointers, positions, postponed, tappedPositions, tappedButtons, reportedPositions, reportedButtons)

        fun without(id: PointerId) = if (id in pointers) {
            copy(pointers = pointers.removing(id), positions = positions.removing(id), postponed = postponed.removing(id))
        } else {
            this
        }

        fun withTapped(id: PointerId, buttons: PointerButtonSet) =
            if (buttons.isEmpty) tappedButtons else tappedButtons.putting(id, (tappedButtons[id] ?: PointerButtonSet.Empty) + buttons)

        fun latestPositions(): PersistentMap<PointerId, Offset> {
            var latest = positions
            pointers.forEach { (id, pointer) ->
                if (latest[id] != pointer.position) latest = latest.putting(id, pointer.position)
            }
            return latest
        }
    }

    private val state = MutableStateFlow(State())

    /** Raised after every move, so that a tick without one has nothing to look for. */
    @Volatile
    private var hasMoved = false

    val positions: Flow<PersistentMap<PointerId, Offset>> = state.map { it.positions }
    val currentPositions get() = state.value.positions

    operator fun get(id: PointerId) = state.value.pointers[id]

    fun getButtonsIncludingTapped(id: PointerId) = state.value.let {
        (it.pointers[id]?.buttons ?: PointerButtonSet.Empty) +
                (it.tappedButtons[id] ?: PointerButtonSet.Empty) +
                (it.reportedButtons[id] ?: PointerButtonSet.Empty)
    }

    fun press(id: PointerId, position: Offset, buttons: PointerButtonSet) = state.update {
        it.copy(
            pointers = it.pointers.putting(id, PressedPointer(buttons, position)),
            positions = it.positions.putting(id, position),
            tappedPositions = it.tappedPositions.putting(id, position),
            tappedButtons = it.withTapped(id, buttons),
        )
    }

    /** Returns whether the pointer [id] is still pressed: a released one stays so. */
    fun setButtons(id: PointerId, buttons: PointerButtonSet) = id in state.getAndUpdate {
        val pointer = it.pointers[id]
        if (pointer == null) {
            it
        } else {
            it.copy(
                pointers = it.pointers.putting(id, pointer.withButtons(buttons)),
                tappedButtons = it.withTapped(id, buttons - pointer.buttons),
            )
        }
    }.pointers

    /** Returns whether the pointer [id] is still pressed. */
    fun move(id: PointerId, position: Offset): Boolean {
        val current = state.value
        if (current.postponed.isNotEmpty() && !keep(id)) return false
        val pointer = current.pointers[id] ?: return false
        pointer.position = position
        hasMoved = true
        return true
    }

    fun release(id: PointerId) = state.getAndUpdate { it.without(id) }.pointers[id]

    fun releaseAll() = state.getAndUpdate { State() }.pointers

    /** Releases the pointer [id] with the [ticks]th [releasePostponed] from now, unless it is moved or kept before. */
    fun postponeRelease(id: PointerId, ticks: Int) = state.update {
        if (id in it.pointers) it.copy(postponed = it.postponed.putting(id, ticks)) else it
    }

    /** Calls off a postponed release. Returns whether the pointer [id] is still pressed. */
    fun keep(id: PointerId): Boolean {
        val current = state.value
        if (current.postponed.isEmpty()) return id in current.pointers
        return id in state.getAndUpdate { if (id in it.postponed) it.copy(postponed = it.postponed.removing(id)) else it }.pointers
    }

    /** Returns the pointers whose postponed release was due with this call. */
    fun releasePostponed(): Map<PointerId, PressedPointer> {
        if (state.value.postponed.isEmpty()) return emptyMap()
        val previous = state.getAndUpdate {
            var next = it
            it.postponed.forEach { (id, ticks) ->
                next = if (ticks > 1) next.copy(postponed = next.postponed.putting(id, ticks - 1)) else next.without(id)
            }
            next
        }
        return previous.postponed.filterValues { it <= 1 }.mapValues { (id, _) -> previous.pointers.getValue(id) }
    }

    /**
     * Publishes the moves and returns what a tick reports: the pressed pointers, and the ones tapped since the previous
     * call where they were pressed. Only allocates after a press or a move.
     */
    fun startTick(): PersistentMap<PointerId, Offset> {
        while (true) {
            val current = state.value
            if (!hasMoved && current.tappedPositions.isEmpty() && current.tappedButtons.isEmpty()) return current.positions
            hasMoved = false
            val next = current.copy(
                positions = current.latestPositions(),
                tappedPositions = persistentMapOf(),
                tappedButtons = persistentMapOf(),
                reportedPositions = current.tappedPositions,
                reportedButtons = current.tappedButtons,
            )
            // Moves made meanwhile may have been read in part, a later one without an earlier one of another pointer.
            if (!hasMoved && state.compareAndSet(current, next)) return next.positionsIncludingReported()
            hasMoved = true
        }
    }

    private fun State.positionsIncludingReported(): PersistentMap<PointerId, Offset> {
        var result = positions
        reportedPositions.forEach { (id, position) -> if (id !in result) result = result.putting(id, position) }
        return result
    }

    fun finishTick() {
        val current = state.value
        if (current.reportedPositions.isEmpty() && current.reportedButtons.isEmpty()) return
        state.update { it.copy(reportedPositions = persistentMapOf(), reportedButtons = persistentMapOf()) }
    }
}
