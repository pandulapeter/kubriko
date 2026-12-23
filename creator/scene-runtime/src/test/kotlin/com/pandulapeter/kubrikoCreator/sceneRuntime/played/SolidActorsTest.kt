/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.played

import com.example.playable.generated.Arrow
import com.example.playable.generated.Bear
import com.example.playable.generated.Beast
import com.example.playable.generated.Boulder
import com.example.playable.generated.Phantom
import com.example.playable.generated.Pilgrim
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.actor.traits.Positionable
import com.pandulapeter.kubriko.helpers.extensions.deg
import com.pandulapeter.kubriko.helpers.extensions.rad
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.types.SceneSize
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Plays solid Actors (`SolidTypes`).
 */
class SolidActorsTest {

    @Test
    fun aSolidActorStopsAtAnotherAndBothCollideOnceAFrame() = playableGameTest {
        val boulder = place(Boulder.metadata, x = 100f)
        val pilgrim = place(Pilgrim.metadata).pushed(500f)
        advanceUntil { pilgrim.boulders == 1f }
        assertEquals(100f - SIZE, pilgrim.x, TOLERANCE)
        assertEquals(1f, boulder.pilgrims)
        advanceFrames(10)
        assertEquals(100f - SIZE, pilgrim.x, TOLERANCE)
        assertEquals(11f, pilgrim.boulders)
        assertEquals(11f, boulder.pilgrims)
        assertEquals(100f, boulder.x)
        assertNoFrameAllocates()
        assertEquals(100f - SIZE, pilgrim.x, TOLERANCE)
    }

    @Test
    fun aSolidActorMovesAsAnyOtherWhereNothingIsInItsWay() = playableGameTest {
        place(Boulder.metadata, x = 100f, y = 100f)
        val pilgrim = place(Pilgrim.metadata).pushed(500f)
        advanceFrames(20)
        assertEquals(20 * 500f * FRAME_SECONDS, pilgrim.x, TOLERANCE)
        assertEquals(0f, pilgrim.boulders)
        pilgrim.pushed(0f)
        assertNoFrameAllocates()
    }

    @Test
    fun aSolidActorSlidesAlongAWallAndAroundACorner() = playableGameTest {
        repeat(5) { place(Boulder.metadata, x = 100f, y = it * SIZE) }
        val along = place(Pilgrim.metadata, x = 100f - SIZE, y = 0f).pushed(200f, 200f)
        advanceFrames(40)
        assertEquals(100f - SIZE, along.x, TOLERANCE)
        assertEquals(40 * 200f * FRAME_SECONDS, along.y, 0.5f)
        remove(along)
        val around = place(Beast.metadata, x = 0f, y = -35f)
        around.pushX = 200f
        around.order = 1f
        advanceFrames(100)
        assertTrue(around.x > 100f + SIZE, "It is at ${around.x}, ${around.y}.")
        assertTrue(around.y <= -SIZE + TOLERANCE)
        around.pushX = 0f
        around.order = 1f
        assertNoFrameAllocates()
    }

    @Test
    fun whatIsNotSolidPassesThroughAndStillHits() = playableGameTest {
        val boulder = place(Boulder.metadata, x = 100f)
        val arrow = place(Arrow.metadata)
        arrow.pushX = 500f
        arrow.order = 1f
        val phantom = place(Phantom.metadata, y = 5f)
        phantom.pushX = 500f
        phantom.order = 1f
        advanceFrames(30)
        assertEquals(30 * 500f * FRAME_SECONDS, arrow.x, TOLERANCE)
        assertEquals(30 * 500f * FRAME_SECONDS, phantom.x, TOLERANCE)
        assertTrue(arrow.boulders > 1f)
        assertEquals(arrow.boulders, boulder.arrows)
        assertNoFrameAllocates()
    }

    @Test
    fun twoSolidActorsWalkingIntoEachOtherStopAndCollideOnceAFrame() = playableGameTest {
        val left = place(Pilgrim.metadata, x = -100f).pushed(300f)
        val right = place(Pilgrim.metadata, x = 100f).pushed(-300f)
        advanceUntil { left.pilgrims > 0f && right.pilgrims > 0f }
        val hits = left.pilgrims
        assertEquals(hits, right.pilgrims)
        advanceFrames(10)
        assertEquals(hits + 10, left.pilgrims)
        assertEquals(hits + 10, right.pilgrims)
        assertEquals(SIZE, right.x - left.x, TOLERANCE)
        assertNoFrameAllocates()
        assertEquals(SIZE, right.x - left.x, TOLERANCE)
    }

    @Test
    fun solidActorsPlacedOnEachOtherArePushedApartButOnlyThoseThatMove() = playableGameTest {
        val boulder = place(Boulder.metadata)
        val pilgrim = place(Pilgrim.metadata, x = 10f)
        val first = place(Pilgrim.metadata, x = 500f)
        val second = place(Pilgrim.metadata, x = 500f)
        val firstBear = place(Bear.metadata, x = -500f)
        val secondBear = place(Bear.metadata, x = -500f)
        val stacked = listOf(place(Boulder.metadata, y = 300f), place(Boulder.metadata, y = 310f))
        advanceFrames()
        assertTrue(pilgrim.x in 10f..20f, "It is pushed out over several frames, now at ${pilgrim.x}.")
        assertEquals(1f, pilgrim.boulders, "They overlap.")
        advanceFrames(60)
        assertEquals(0f, boulder.x)
        assertEquals(SIZE, pilgrim.x, 0.1f)
        assertTrue(maxOf(abs(first.x - second.x), abs(first.y - second.y)) >= SIZE - 0.1f)
        assertTrue(hypot(firstBear.x - secondBear.x, firstBear.y - secondBear.y) >= SIZE - 0.1f)
        assertEquals(listOf(300f, 310f), stacked.map { it.y })
        assertNoFrameAllocates()
    }

    @Test
    fun aSolidActorThatJumpedOntoAnotherOrGrewIntoItIsPushedOut() = playableGameTest {
        place(Boulder.metadata, x = JUMP_X + 5f)
        val jumping = place(Pilgrim.metadata)
        jumping.order = 2f
        advanceFrames(60)
        assertEquals(JUMP_X + 5f - SIZE, jumping.x, 0.1f)
        place(Boulder.metadata, x = -100f)
        val growing = place(Pilgrim.metadata, x = -100f + SIZE)
        growing.order = 4f
        advanceFrames(60)
        assertEquals(-100f + (SIZE + GROWN_SIZE) / 2, growing.x, 0.1f)
        assertNoFrameAllocates()
    }

    @Test
    fun theLongestFrameDoesNotPassThroughAWallAsThickAsTheActor() = playableGameTest(frameDurationInMilliseconds = 100) {
        place(Boulder.metadata, x = 1_000f)
        val pilgrim = place(Pilgrim.metadata, y = 15f).pushed(30_000f)
        val fromTheRight = place(Bear.metadata, x = 2_000f)
        fromTheRight.pushX = -30_000f
        fromTheRight.order = 1f
        advanceFrames(3)
        assertEquals(1_000f - SIZE, pilgrim.x, TOLERANCE)
        assertEquals(1_000f + SIZE, fromTheRight.x, TOLERANCE)
        assertNoFrameAllocates()
    }

    @Test
    fun aFastSolidActorClippingTheEndOfAnotherStopsRatherThanBeingThrownPastIt() = playableGameTest {
        place(Boulder.metadata, x = 100f)
        val pilgrim = place(Pilgrim.metadata, y = 25f).pushed(1_250f)
        advanceFrames(20)
        assertEquals(100f - SIZE, pilgrim.x, TOLERANCE)
        assertEquals(25f, pilgrim.y, TOLERANCE)
        assertNoFrameAllocates()
    }

    @Test
    fun aSolidActorPressedIntoAnotherOnEveryFrameByOtherThanItsVelocityCollidesOnceAFrame() = playableGameTest {
        val boulder = place(Boulder.metadata, x = 100f)
        val pilgrim = place(Pilgrim.metadata)
        repeat(10) {
            pilgrim.order = 5f
            advanceFrames()
            assertEquals(it + 1f, pilgrim.boulders)
            assertEquals(it + 1f, boulder.pilgrims)
        }
        assertNoFrameAllocates()
    }

    @Test
    fun solidActorsOfAnotherGameAreInNoOnesWay() = playableGameTest {
        place(Boulder.metadata, x = 100f)
        playableGameTest {
            val pilgrim = place(Pilgrim.metadata).pushed(500f)
            advanceFrames(20)
            assertEquals(20 * 500f * FRAME_SECONDS, pilgrim.x, TOLERANCE)
        }
        val pilgrim = place(Pilgrim.metadata).pushed(500f)
        advanceFrames(20)
        assertEquals(100f - SIZE, pilgrim.x, TOLERANCE)
    }

    @Test
    fun aSolidActorBouncesOffAnother() = playableGameTest {
        place(Boulder.metadata, x = 100f)
        listOf(place(Beast.metadata), place(Bear.metadata, y = 5f, x = 200f)).forEachIndexed { index, beast ->
            val speed = if (index == 0) 500f else -500f
            beast.bounces = 1f
            beast.pushX = speed
            beast.order = 1f
            advanceUntil { beast.velocity.x.raw == -speed }
            advanceFrames(5)
            assertTrue(abs(beast.x - 100f) > SIZE + 5f)
            beast.pushX = 0f
            beast.order = 1f
        }
        assertNoFrameAllocates()
    }

    @Test
    fun aWalkToAPlaceBehindASolidActorWaitsThereUntilTheWayIsFree() = playableGameTest {
        val boulder = place(Boulder.metadata, x = 100f)
        val pilgrim = place(Pilgrim.metadata)
        pilgrim.order = 3f
        advanceFrames(100)
        assertEquals(100f - SIZE, pilgrim.x, TOLERANCE)
        assertEquals(0f, pilgrim.arrivals)
        assertNoFrameAllocates()
        remove(boulder)
        advanceUntil { pilgrim.arrivals == 1f }
        assertEquals(WALK_X, pilgrim.x, TOLERANCE)
    }

    @Test
    fun aTurnedBoulderStopsAndSlidesByItsOwnShape() = playableGameTest {
        add(Boulder.State(body = BoxBody(initialSize = SceneSize(SIZE.sceneUnit, SIZE.sceneUnit), initialRotation = 45f.deg.rad)).restore())
        val bear = place(Bear.metadata, x = -200f, y = -10f)
        bear.pushX = 300f
        bear.order = 1f
        advanceFrames(150)
        assertTrue(bear.x > 60f, "It slid over the corner facing it, to ${bear.x}, ${bear.y}.")
        assertTrue(bear.y < -SIZE)
        assertNoFrameAllocates()
    }

    @Test
    fun aVelocityThatIsNoNumberStopsNothingElse() = playableGameTest {
        place(Boulder.metadata, x = 100f)
        place(Pilgrim.metadata, y = 500f).pushed(Float.NaN)
        place(Pilgrim.metadata, y = -500f).pushed(Float.POSITIVE_INFINITY)
        val pilgrim = place(Pilgrim.metadata).pushed(500f)
        advanceFrames(50)
        assertEquals(100f - SIZE, pilgrim.x, TOLERANCE)
        assertNoFrameAllocates()
    }

    private fun Pilgrim.pushed(x: Float, y: Float = 0f) = apply {
        pushX = x
        pushY = y
        order = 1f
    }

    private val Positionable.x get() = body.position.x.raw
    private val Positionable.y get() = body.position.y.raw

    private companion object {
        const val SIZE = 40f
        const val GROWN_SIZE = 80f
        const val JUMP_X = 300f
        const val WALK_X = 200f
        const val FRAME_SECONDS = 0.016f
        const val TOLERANCE = 0.06f
    }
}
