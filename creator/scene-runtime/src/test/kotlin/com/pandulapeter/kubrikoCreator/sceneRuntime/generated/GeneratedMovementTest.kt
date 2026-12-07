/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.generated

import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.testFixtures.measureAllocatedBytesPerRun
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Runs the movement step every generated game moves its Actors towards a place by, as `codegen/GeneratedMovement.kt` among
 * core's resources has it, moving the position by the velocity as a generated Actor's update does.
 */
class GeneratedMovementTest {
    private var position = SceneOffset.Zero

    /**
     * One frame of walking towards [x] and [y]: whether the Actor was there before moving, as a moving Block asks.
     */
    private fun walk(x: Float, y: Float, speed: Float, deltaTimeInMilliseconds: Int = 16): Boolean {
        if (GeneratedMovement.isThere(position, x, y)) return true
        val velocity = GeneratedMovement.velocityTowards(position, x, y, speed, deltaTimeInMilliseconds)
        position += velocity * (deltaTimeInMilliseconds.coerceAtMost(33) / 1000f)
        return false
    }

    private fun framesToArrive(x: Float, y: Float, speed: Float, deltaTimeInMilliseconds: Int = 16): Int {
        var frames = 0
        while (!walk(x, y, speed, deltaTimeInMilliseconds)) {
            frames++
            check(frames < 10_000) { "Never arrived." }
        }
        return frames
    }

    @Test
    fun anActorWalksAtItsSpeedAndLandsOnThePlaceRatherThanPassingIt() {
        assertEquals(63, framesToArrive(100f, 0f, speed = 100f), "100 units at 1.6 a frame, the last frame shorter.")
        assertEquals(100f, position.x.raw, 0.01f)
        assertEquals(0f, position.y.raw)
        position = SceneOffset.Zero
        assertEquals(1, framesToArrive(3f, 4f, speed = 1000f), "One frame reaches it.")
        assertEquals(3f, position.x.raw, 0.01f)
        assertEquals(4f, position.y.raw, 0.01f)
    }

    @Test
    fun aDiagonalWalkKeepsItsSpeed() {
        walk(300f, 400f, speed = 500f, deltaTimeInMilliseconds = 10)
        assertEquals(3f, position.x.raw, 0.001f)
        assertEquals(4f, position.y.raw, 0.001f)
    }

    @Test
    fun aHitchMovesItNoFurtherThanTheLongestStep() {
        walk(1000f, 0f, speed = 100f, deltaTimeInMilliseconds = 500)
        assertEquals(3.3f, position.x.raw, 0.001f)
    }

    @Test
    fun noSpeedStandsStillAndNoPlaceIsThereAlready() {
        listOf(0f, -50f, Float.NaN).forEach { speed ->
            assertFalse(walk(100f, 0f, speed), "Speed $speed")
            assertEquals(SceneOffset.Zero, position)
        }
        assertTrue(walk(Float.NaN, 0f, speed = 100f), "A place that is no number.")
        assertTrue(walk(0f, Float.POSITIVE_INFINITY, speed = 100f), "One endlessly far.")
        assertTrue(GeneratedMovement.isThere(SceneOffset(5f.sceneUnit, 5f.sceneUnit), 5.005f, 5f), "Near enough.")
        assertFalse(walk(Float.MAX_VALUE, Float.MAX_VALUE, speed = 100f), "As far as a number goes.")
        assertTrue(position.x.raw.isFinite() && position.y.raw.isFinite())
    }

    @Test
    fun aFrameWithNoTimeLandsNowhereFurtherAndHasNoVelocity() {
        assertFalse(walk(10f, 0f, speed = 100f, deltaTimeInMilliseconds = 0))
        assertEquals(SceneOffset.Zero, position)
        assertEquals(SceneOffset.Zero, GeneratedMovement.velocityTowards(SceneOffset.Zero, 0.5f, 0f, speed = 100f, deltaTimeInMilliseconds = 0), "Near the place too.")
        assertEquals(SceneOffset.Zero, GeneratedMovement.velocityTowards(SceneOffset.Zero, 0.5f, 0f, speed = 100f, deltaTimeInMilliseconds = -16))
    }

    /**
     * One frame of keeping [distance] from [x] and [y], away from it if [isAway]: whether the Actor moved.
     */
    private fun keep(x: Float, y: Float, distance: Float, isAway: Boolean, speed: Float = 100f, deltaTimeInMilliseconds: Int = 16): Boolean {
        val velocity = GeneratedMovement.velocityToDistance(position, x, y, distance, speed, deltaTimeInMilliseconds, isAway)
        position += velocity * (deltaTimeInMilliseconds.coerceAtMost(33) / 1000f)
        return velocity != SceneOffset.Zero
    }

    private fun framesToKeep(x: Float, y: Float, distance: Float, isAway: Boolean): Int {
        var frames = 0
        while (keep(x, y, distance, isAway)) {
            frames++
            check(frames < 10_000) { "Never got there." }
        }
        return frames
    }

    @Test
    fun followingStopsAtTheDistanceAndOnlyMovesWhileFarther() {
        assertEquals(32, framesToKeep(100f, 0f, distance = 50f, isAway = false), "50 units at 1.6 a frame, the last frame shorter.")
        assertEquals(50f, position.x.raw, 0.01f)
        assertFalse(keep(60f, 0f, distance = 50f, isAway = false), "Near enough already.")
        assertFalse(keep(50f, 0f, distance = 0f, isAway = false), "Right on the place.")
        position = SceneOffset.Zero
        framesToKeep(0f, 0f, distance = 0f, isAway = false)
        assertEquals(SceneOffset.Zero, position)
        framesToKeep(-30f, 40f, distance = 0f, isAway = false)
        assertEquals(-30f, position.x.raw, 0.01f)
        assertEquals(40f, position.y.raw, 0.01f)
    }

    @Test
    fun keepingAwayLeavesStraightAwayUntilTheDistanceAndOnlyWhileNearer() {
        position = SceneOffset(-30f.sceneUnit, -40f.sceneUnit)
        framesToKeep(0f, 0f, distance = 100f, isAway = true)
        assertEquals(-60f, position.x.raw, 0.01f)
        assertEquals(-80f, position.y.raw, 0.01f)
        assertFalse(keep(0f, 0f, distance = 50f, isAway = true), "Far enough already.")
        position = SceneOffset.Zero
        assertTrue(keep(0f, 0f, distance = 10f, isAway = true), "Right on the place, it goes to the right.")
        assertTrue(position.x.raw > 0f && position.y.raw == 0f)
    }

    @Test
    fun noDistanceThatIsANumberAndNoPlaceStandStill() {
        listOf(Float.NaN, Float.POSITIVE_INFINITY).forEach { distance ->
            assertFalse(keep(100f, 0f, distance, isAway = false), "Following at $distance")
            assertFalse(keep(100f, 0f, distance, isAway = true), "Keeping away at $distance")
        }
        assertFalse(keep(Float.NaN, 0f, distance = 10f, isAway = true))
        assertFalse(keep(Float.POSITIVE_INFINITY, 0f, distance = 10f, isAway = false))
        assertFalse(keep(100f, 0f, distance = 10f, isAway = false, speed = 0f))
        assertEquals(SceneOffset.Zero, position)
    }

    @Test
    fun aWanderReachesEvenlyWithinItsDistanceAndNowhereWithoutOne() {
        assertEquals(0f, GeneratedMovement.reachWithin(100f, 0f))
        assertEquals(50f, GeneratedMovement.reachWithin(100f, 0.25f), 0.001f, "A quarter of the circle's area lies within half its radius.")
        assertEquals(100f, GeneratedMovement.reachWithin(100f, 1f))
        listOf(0f, -10f, Float.NaN, Float.POSITIVE_INFINITY).forEach { assertEquals(0f, GeneratedMovement.reachWithin(it, 0.5f), "Distance $it") }
    }

    @Test
    fun walkingAllocatesNothing() {
        val bytes = measureAllocatedBytesPerRun {
            position = SceneOffset.Zero
            walk(100f, 50f, speed = 120f)
            keep(100f, 50f, distance = 30f, isAway = false)
            keep(0f, 0f, distance = 30f, isAway = true)
        }
        assertEquals(0.0, bytes, 0.01)
    }
}
