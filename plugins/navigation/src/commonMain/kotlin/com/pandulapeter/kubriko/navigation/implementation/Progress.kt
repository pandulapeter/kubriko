/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.navigation.implementation

import kotlin.math.min

/**
 * Tells an actor that gets ahead on its way from one that is held up, and gives up on one that keeps being held up around the
 * same place.
 */
internal class Progress {
    private var nearestToNext = Float.POSITIVE_INFINITY
    private var heldUpFor = 0
    private var waitingFor = 0

    /**
     * How far the actor could have moved since it last got nearer to the next place.
     */
    private var couldMoveBy = 0f

    /**
     * How many times in a row it was held up around the same place, which is (heldUpX, heldUpY).
     */
    private var heldUpCount = 0
    private var heldUpX = 0f
    private var heldUpY = 0f

    /**
     * Whether another way was found since it was last held up. Until then that is the same as before, however long it takes.
     */
    private var hasNewWay = true

    val hasGivenUp get() = heldUpCount >= HELD_UP_COUNT_TO_GIVE_UP

    fun reset() {
        onNextReached()
        heldUpCount = 0
        hasNewWay = true
    }

    /**
     * To be called when the actor goes to another place from now on, which isn't any progress yet.
     */
    fun onNextChanged() {
        nearestToNext = Float.POSITIVE_INFINITY
    }

    fun onWayFound() {
        onNextChanged()
        waitingFor = 0
        hasNewWay = true
    }

    /**
     * To be called on every frame the actor waits for its way on, and returns whether that has just become long.
     */
    fun noteWaiting(deltaTimeInMilliseconds: Int): Boolean {
        val waitedFor = waitingFor
        waitingFor += deltaTimeInMilliseconds
        return waitedFor < LONG_WAIT_IN_MILLISECONDS && waitingFor >= LONG_WAIT_IN_MILLISECONDS
    }

    fun onNextReached() {
        nearestToNext = Float.POSITIVE_INFINITY
        heldUpFor = 0
    }

    /**
     * To be called when the place the actor goes to moved, so that one following it isn't held up for getting no nearer.
     */
    fun onNextMoved(distance: Float) {
        nearestToNext += distance
    }

    /**
     * To be called when there may be another way for one that gave up.
     */
    fun tryAgain() {
        heldUpCount = 0
    }

    /**
     * To be called on every frame with the place the actor is at and its [distance] from the next one, and returns whether it was
     * held up for long enough to look for another way.
     */
    fun note(x: Float, y: Float, distance: Float, maximumStep: Float, radius: Float, deltaTimeInMilliseconds: Int): Boolean {
        if (heldUpCount > 0 && distanceBetween(x, y, heldUpX, heldUpY) > radius) heldUpCount = 0
        // A slow actor gets ahead by less than the tolerance in the time it takes to count as held up.
        if (distance < nearestToNext - min(CellLayer.toleranceOf(radius), couldMoveBy * PROGRESS_SHARE)) {
            // The first distance measured on a new way isn't any progress yet.
            if (nearestToNext.isFinite()) heldUpFor = 0
            nearestToNext = distance
            couldMoveBy = 0f
        }
        couldMoveBy += maximumStep
        heldUpFor += deltaTimeInMilliseconds
        if (heldUpFor < HELD_UP_AFTER_IN_MILLISECONDS) return false
        heldUpFor = 0
        if (!hasNewWay) return true
        hasNewWay = false
        if (heldUpCount == 0) {
            heldUpX = x
            heldUpY = y
        }
        heldUpCount++
        return true
    }

    private companion object {

        // Longer than something has to stand still to be in the way, so what holds it up is by then.
        const val HELD_UP_AFTER_IN_MILLISECONDS = 600
        const val HELD_UP_COUNT_TO_GIVE_UP = 3
        const val LONG_WAIT_IN_MILLISECONDS = 1_000

        /**
         * The share of what the actor could have moved by that counts as getting ahead.
         */
        const val PROGRESS_SHARE = 0.1f
    }
}
