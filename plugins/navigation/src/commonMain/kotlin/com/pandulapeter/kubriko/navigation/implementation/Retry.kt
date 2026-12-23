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
 * When an actor whose way isn't the best there could be has it looked for again: once something changed that may have opened a better
 * one, but the more rarely the more often that was in vain, since in a crowd something changes all the time.
 */
internal class Retry {
    private var hasChanged = false
    private var pauseLeft = 0
    private var pause = SHORTEST_PAUSE_IN_MILLISECONDS

    fun reset() {
        hasChanged = false
        pauseLeft = 0
        pause = SHORTEST_PAUSE_IN_MILLISECONDS
    }

    /**
     * To be called when there may be a better way than the one the actor has, and with [isLater] if that keeps happening.
     */
    fun onChanged(isLater: Boolean = false) {
        hasChanged = true
        if (isLater && pauseLeft <= 0) pauseLeft = SHORTEST_PAUSE_IN_MILLISECONDS
    }

    fun onPathReplaced() {
        hasChanged = false
    }

    /**
     * To be called with whether the way that was found is all the way to the destination, and whether it ends nearer to it than the one
     * before.
     */
    fun onPlanned(reachesDestination: Boolean, isNearer: Boolean) {
        pause = if (reachesDestination || isNearer) SHORTEST_PAUSE_IN_MILLISECONDS else min(pause * 2, LONGEST_PAUSE_IN_MILLISECONDS)
        if (!reachesDestination) pauseLeft = pause
    }

    /**
     * To be called on every frame, and returns whether it is time to look again.
     */
    fun isDue(deltaTimeInMilliseconds: Int): Boolean {
        if (pauseLeft > 0) pauseLeft -= deltaTimeInMilliseconds
        return hasChanged && pauseLeft <= 0
    }

    private companion object {
        const val SHORTEST_PAUSE_IN_MILLISECONDS = 500
        const val LONGEST_PAUSE_IN_MILLISECONDS = 4_000
    }
}
