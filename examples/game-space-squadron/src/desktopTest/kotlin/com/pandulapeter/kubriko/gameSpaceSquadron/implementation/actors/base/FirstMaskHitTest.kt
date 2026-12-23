/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.gameSpaceSquadron.implementation.actors.base

import com.pandulapeter.kubriko.collision.mask.CircleCollisionMask
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.test.Test
import kotlin.test.assertEquals

class FirstMaskHitTest {

    private fun at(x: Float, y: Float) = SceneOffset(x.sceneUnit, y.sceneUnit)

    private fun target(x: Float, y: Float) = CircleCollisionMask(initialRadius = 20f.sceneUnit, initialPosition = at(x, y))

    @Test
    fun theNearestTargetOnTheWayIsHit() {
        val targets = listOf(target(0f, -300f), target(0f, -100f), target(200f, -50f))

        assertEquals(1, targets.indexOfFirstHit(start = at(0f, 0f), end = at(0f, -500f)))
    }

    @Test
    fun aTargetThatMovedOverTheStartIsHit() {
        val targets = listOf(target(0f, -100f), target(0f, 5f))

        assertEquals(1, targets.indexOfFirstHit(start = at(0f, 0f), end = at(0f, -500f)))
    }

    @Test
    fun nothingOnTheWayIsNoHit() {
        assertEquals(-1, listOf(target(200f, -100f), target(0f, -600f)).indexOfFirstHit(start = at(0f, 0f), end = at(0f, -500f)))
    }

    /** Whatever the frame rate, and wherever in a frame's movement the two meet. */
    @Test
    fun everyShotHitsATargetFlyingTowardsIt() {
        for (frameTime in listOf(8f, 16f, 33f, 100f)) {
            for (distance in 200..400) {
                val target = target(0f, -distance.toFloat())
                var y = 0f
                var hasHit = false
                while (!hasHit && y > -1_000f) {
                    val previousY = y
                    y -= frameTime * 1f
                    hasHit = listOf(target).indexOfFirstHit(start = at(0f, previousY), end = at(0f, y)) == 0
                    target.position += at(0f, frameTime * 0.2f)
                }
                assertEquals(true, hasHit, "Frames of $frameTime ms, from $distance away")
            }
        }
    }
}
