/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.helpers

import com.pandulapeter.kubriko.implementation.yieldToPlatform
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds

/**
 * Paces one long job by time, so that it gives its thread back at regular intervals however fast the device is: the job
 * calls [yieldIfDue] between small steps of its work, and only the call that finds the budget spent suspends.
 *
 * A bare `yield()` is not enough on the web, where the coroutine dispatcher runs several of them before the browser gets
 * its turn to take input and draw. The pause taken here lets the browser have that turn every time, also in a hidden tab,
 * where timers and animation frames slow down or stop. On every other platform it is a `yield()`.
 *
 * Used by one coroutine at a time. The first slice starts when this is created.
 *
 * @param budget How long the job may hold its thread. A step between two calls that takes longer than that still runs
 *   to its end, so steps should be short next to it.
 */
class WorkSlicer internal constructor(
    budget: Duration,
    private val clock: TickClock,
) {

    /** Creates a slicer that gives the thread back each time [budget] has been spent. */
    constructor(budget: Duration = DEFAULT_BUDGET) : this(budget, TickClock.Monotonic)

    private val budgetInNanoseconds = budget.inWholeNanoseconds
    private var sliceStart = clock.nowInNanoseconds()

    /** Gives the thread back if the budget has been spent, and starts the next slice then. Cheap to call when it has not. */
    suspend fun yieldIfDue() {
        if (clock.nowInNanoseconds() - sliceStart < budgetInNanoseconds) return
        yieldToPlatform()
        restart()
    }

    internal fun restart() {
        sliceStart = clock.nowInNanoseconds()
    }

    companion object {
        /** The default budget: a quarter of a 60 fps frame, for work that runs while the game is being drawn. */
        val DEFAULT_BUDGET = 4.milliseconds
    }
}
