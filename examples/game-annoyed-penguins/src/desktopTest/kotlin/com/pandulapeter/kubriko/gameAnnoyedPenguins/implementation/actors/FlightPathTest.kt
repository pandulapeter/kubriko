/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.gameAnnoyedPenguins.implementation.actors

import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class FlightPathTest {

    private fun isReached(x: Int, y: Int, start: SceneOffset = offset(0, 0), end: SceneOffset = offset(400, 0)) =
        isWithinReachOfPath(point = offset(x, y), start = start, end = end, reach = 100.sceneUnit)

    private fun offset(x: Int, y: Int) = SceneOffset(x.sceneUnit, y.sceneUnit)

    @Test
    fun aPointBesideThePathIsReachedFromTheMiddleOfIt() {
        assertTrue(isReached(200, 99))
        assertFalse(isReached(200, 101))
    }

    @Test
    fun aPointBeyondEitherEndIsReachedFromThatEndOnly() {
        assertTrue(isReached(-99, 0))
        assertFalse(isReached(-101, 0))
        assertTrue(isReached(499, 0))
        assertFalse(isReached(501, 0))
    }

    @Test
    fun somethingStandingStillReachesWhatIsNearIt() {
        assertTrue(isReached(99, 0, end = offset(0, 0)))
        assertFalse(isReached(0, 101, end = offset(0, 0)))
    }
}
