/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.audioPlayback.implementation

import kotlinx.coroutines.delay
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** Keeps a track moving on in real time while no audio device sets its pace, and tells when to try for a device again. */
internal class SilentPlayback(
    private val timeSource: TimeSource,
) {
    private var start: TimeMark? = null

    /** How much of the track has passed since [start]. */
    private var position = Duration.ZERO

    /** In real time, not in the track's, as an attempt may take so long that the track has as much to catch up with. */
    private var nextAttempt: TimeMark? = null
    private var attemptInterval = MINIMUM_ATTEMPT_INTERVAL

    val isOngoing get() = start != null
    val shouldTryDevice get() = nextAttempt?.hasPassedNow() != false

    /** To be called once an attempt has failed. */
    fun postponeNextAttempt() {
        nextAttempt = timeSource.markNow() + attemptInterval
        attemptInterval = (attemptInterval * 2).coerceAtMost(MAXIMUM_ATTEMPT_INTERVAL)
    }

    /** Suspends until the next [duration] of the track is over, starting the silence if it isn't ongoing. */
    suspend fun pass(duration: Duration) {
        val start = start ?: timeSource.markNow().also { start = it }
        position += duration
        val remaining = position - start.elapsedNow()
        when {
            remaining.isPositive() -> delay(remaining)
            // Trying for a device may take long, which is caught up with, but not the hours a computer was asleep.
            remaining < -MAXIMUM_LAG -> skipToNow()
        }
    }

    /** Leaves the time that passed since the last frame, such as a pause, out of the track's. */
    fun skipToNow() {
        if (isOngoing) start = timeSource.markNow() - position
    }

    fun end() {
        start = null
        position = Duration.ZERO
        nextAttempt = null
        attemptInterval = MINIMUM_ATTEMPT_INTERVAL
    }

    private companion object {
        val MINIMUM_ATTEMPT_INTERVAL = 100.milliseconds
        val MAXIMUM_ATTEMPT_INTERVAL = 1.seconds
        val MAXIMUM_LAG = 5.seconds
    }
}
