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

import androidx.compose.ui.input.key.Key
import com.example.playable.generated.Booth
import com.example.playable.generated.Captive
import com.example.playable.generated.Hedge
import com.example.playable.generated.Hiker
import com.example.playable.generated.Pacer
import com.example.playable.generated.PacerBase
import com.example.playable.generated.Quarry
import com.example.playable.generated.Rambler
import com.example.playable.generated.SceneMarker
import com.example.playable.generated.Spotter
import com.example.playable.generated.Visitor
import com.pandulapeter.kubriko.actor.traits.Positionable
import com.pandulapeter.kubriko.gameTesting.GameTest
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sign
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Plays the types of `MovingSensingAndInteractingTypes`: where each moving Block takes its Actor, what ends it, and the
 * velocity it leaves, what an Actor sees and measures, and who is offered an interaction and hears about it.
 */
class MovingSensingAndInteractingTest {

    @Test
    fun anActorBouncesOffWhatItMovesIntoAndOnlyThen() = playableGameTest {
        // An edge of the screen, 960 and 540 away, is reached by the Actor's own half, 40.
        listOf(Pair(-850f, 0f), Pair(850f, 0f), Pair(0f, -450f), Pair(0f, 450f)).forEach { (x, y) -> assertBounces(x, y, x.sign * SPEED, y.sign * SPEED) }
        place(Hedge.metadata)
        listOf(Pair(1f, 0f), Pair(-1f, 0f), Pair(0f, 1f), Pair(0f, -1f)).forEach { (x, y) -> assertBounces(x * -100f, y * -100f, x * SPEED, y * SPEED) }
        val leaving = place(Rambler.metadata, x = 30f)
        push(leaving, SPEED, 0f)
        assertEquals(SPEED, leaving.velocity.x.raw, "It already moves away.")
        remove(leaving)
        assertNoFrameAllocates()
    }

    @Test
    fun anActorTurnsAwayFromAnEdgeInACustomBlockWhereverItIsCalled() = playableGameTest {
        listOf(-1f, 1f).forEach { side ->
            assertTurnsBack(place(Pacer.metadata, x = side * 900f), side)
            val captive = place(Captive.metadata, x = side * 900f)
            assertTurnsBack(captive, side)
            assertEquals(1f, captive.calls, "Its edge Event ran once.")
        }
        assertNoFrameAllocates()
    }

    @Test
    fun anActorPutElsewhereForgetsTheEdgeItWasAt() = playableGameTest {
        val pacer = place(Pacer.metadata, x = 0f)
        pacer.pushX = SPEED
        pacer.order = 1f
        advanceFrames()
        pacer.order = 0f
        pacer.body.position = SceneOffset(919f.sceneUnit, 0f.sceneUnit)
        advanceFrames()
        assertTrue(pacer.body.position.x.raw > 920f, "Its last move reached past the edge.")
        pacer.body.position = SceneOffset.Zero
        advanceFrames(20)
        assertEquals(SPEED, pacer.velocity.x.raw, "It keeps moving towards the edge it is far from.")
    }

    /**
     * Pushes [pacer] over the edge of the screen at its [side], 960 away, which its own half, 40, reaches first.
     */
    private fun GameTest.assertTurnsBack(pacer: PacerBase, side: Float) {
        pacer.pushX = side * SPEED
        pacer.order = 1f
        advanceFrames()
        assertEquals(side * SPEED, pacer.velocity.x.raw)
        pacer.order = 0f
        advanceUntil { pacer.velocity.x.raw == -side * SPEED }
        assertEquals(920f, abs(pacer.body.position.x.raw), SPEED * 0.05f)
        advanceFrames(20)
        assertEquals(-side * SPEED, pacer.velocity.x.raw, "It keeps moving away.")
    }

    @Test
    fun aWalkBesideWhatTheActorBouncesOffStillEndsWithItsRoutine() = playableGameTest {
        place(Hedge.metadata, x = -10f)
        val rambler = place(Rambler.metadata)
        rambler.order = 2f
        advanceFrames(3)
        assertEquals(SPEED, rambler.velocity.x.raw)
        rambler.order = 3f
        advanceFrames(2)
        val stoppedAt = rambler.body.position
        assertTrue(stoppedAt.x.raw < 40f, "It still overlaps the Hedge.")
        assertNoFrameAllocates()
        assertEquals(stoppedAt, rambler.body.position)
    }

    @Test
    fun aWalkLandsOnItsPointStandsStillAndGoesOnOnTheNextFrame() = playableGameTest {
        val hiker = place(Hiker.metadata)
        hiker.start("walkToPoint")
        advanceFrames()
        assertEquals(STEP, hiker.x, TOLERANCE)
        advanceFrames(WALK_FRAMES - 1)
        assertEquals(POINT_X, hiker.x, TOLERANCE)
        assertEquals(0f, hiker.ends)
        advanceFrames()
        assertEquals(1f, hiker.ends)
        assertEquals(0f, hiker.losses, "A point is never lost.")
        assertEquals(SceneOffset.Zero, hiker.velocity)
        assertNoFrameAllocates()
        assertEquals(POINT_X, hiker.x, TOLERANCE)
        assertEquals(1f, hiker.ends)
    }

    @Test
    fun aWalkFollowsItsActorAndGoesOnToItsMarkerAndBackToItsStart() = playableGameTest {
        val hiker = place(Hiker.metadata, x = -20f)
        val quarry = place(Quarry.metadata, x = 100f)
        place(SceneMarker.metadata, x = 60f, y = 10f)
        place(SceneMarker.metadata, x = 80f, y = 40f).actorName = MARKER
        hiker.start("walkToQuarry")
        advanceFrames(2)
        quarry.moveTo(0f, 50f)
        advanceUntil { hiker.ends == 1f }
        hiker.assertIsAt(0f, 50f)
        assertEquals(0f, hiker.losses, "It reached it.")
        hiker.start("walkToMarker")
        advanceUntil { hiker.ends == 2f }
        hiker.assertIsAt(80f, 40f)
        hiker.start("walkToStart")
        advanceUntil { hiker.ends == 3f }
        hiker.assertIsAt(-20f, 0f)
        assertNoFrameAllocates()
    }

    @Test
    fun aBlockGoesOnAtOnceWithoutAnActorOrOnceItsActorIsRemoved() = playableGameTest {
        ENDED_BY_LOSS.forEach { routine ->
            val hiker = place(Hiker.metadata, y = 20f)
            hiker.start(routine)
            advanceFrames()
            assertEquals(1f, hiker.ends, "$routine has no Actor to go after.")
            assertEquals(1f, hiker.losses, routine)
            listOf<GameTest.(Quarry) -> Unit>({ remove(it) }, { it.order = REMOVE }).forEachIndexed { way, leave ->
                val quarry = place(Quarry.metadata, x = -1000f)
                hiker.start(routine)
                advanceFrames(2)
                assertEquals(1f + way, hiker.ends, "$routine goes on while the Actor is there.")
                leave(quarry)
                advanceFrames(2)
                assertEquals(2f + way, hiker.ends, "$routine, way $way")
                assertEquals(2f + way, hiker.losses, "$routine, way $way")
                assertEquals(SceneOffset.Zero, hiker.velocity, "$routine leaves it standing.")
            }
            assertNoFrameAllocates()
            remove(hiker)
        }
    }

    @Test
    fun theBlocksAfterAMovingBlockLeaveTheVelocityTheySet() = playableGameTest {
        val hiker = place(Hiker.metadata)
        hiker.drifts = 1f
        hiker.driftY = 30f
        hiker.start("walkToPoint")
        advanceFrames(WALK_FRAMES + 1)
        assertEquals(SceneOffset(0f.sceneUnit, 30f.sceneUnit), hiker.velocity)
        advanceFrames(100)
        hiker.assertIsAt(POINT_X, 30f * 101 * FRAME_SECONDS)
        assertNoFrameAllocates()
        assertEquals(SceneOffset(0f.sceneUnit, 30f.sceneUnit), hiker.velocity)
    }

    @Test
    fun aVelocitySetAfterAWalkStaysThoughItIsTheOneItWalkedWith() = playableGameTest {
        val hiker = place(Hiker.metadata)
        val quarry = place(Quarry.metadata, x = 1000f)
        hiker.drifts = 1f
        hiker.driftX = SPEED
        hiker.start("walkToQuarry")
        advanceFrames(2)
        remove(quarry)
        advanceFrames(2)
        assertEquals(1f, hiker.losses)
        assertEquals(SceneOffset(SPEED.sceneUnit, 0f.sceneUnit), hiker.velocity, "Set by the routine that lost its Actor.")
        hiker.moveTo(0f, 0f)
        hiker.start("walkToPoint")
        advanceFrames(2)
        hiker.bolts = 1f
        hiker.order = STOP
        advanceFrames(2)
        assertEquals(SceneOffset(SPEED.sceneUnit, 0f.sceneUnit), hiker.velocity, "Set as the routine was stopped.")
        assertNoFrameAllocates()
    }

    @Test
    fun aStoppedRoutineLeavesItsActorStanding() = playableGameTest {
        place(Quarry.metadata, x = 1000f, y = 1000f)
        listOf("walkToPoint", "follow", "wanderAtStart", "patrol").forEach { routine ->
            val hiker = place(Hiker.metadata)
            hiker.start(routine)
            advanceFrames(2)
            assertTrue(hiker.velocity != SceneOffset.Zero, routine)
            hiker.order = STOP
            advanceFrames()
            assertEquals(SceneOffset.Zero, hiker.velocity, routine)
            assertNoFrameAllocates()
            assertEquals(0f, hiker.ends, routine)
            remove(hiker)
        }
    }

    @Test
    fun followingKeepsNearAndLeavesTheVelocityAloneThere() = playableGameTest {
        val hiker = place(Hiker.metadata)
        val quarry = place(Quarry.metadata, x = 100f)
        hiker.start("follow")
        advanceFrames(100)
        hiker.assertIsAt(100f - DISTANCE, 0f)
        assertEquals(SceneOffset.Zero, hiker.velocity)
        hiker.velocity = SceneOffset(0f.sceneUnit, 10f.sceneUnit)
        hiker.moveTo(100f, -20f)
        advanceFrames(100)
        hiker.assertIsAt(100f, -20f + 10f * 100 * FRAME_SECONDS)
        hiker.velocity = SceneOffset.Zero
        quarry.moveTo(100f, 200f)
        advanceFrames(100)
        assertEquals(DISTANCE, hiker.distanceTo(quarry.body.position), TOLERANCE)
        assertNoFrameAllocates()
        assertEquals(0f, hiker.ends)
    }

    @Test
    fun keepingAwayStaysFarAndLeavesTheVelocityAloneThere() = playableGameTest {
        val hiker = place(Hiker.metadata)
        val quarry = place(Quarry.metadata, x = 10f)
        hiker.start("keepAway")
        advanceFrames(100)
        hiker.assertIsAt(10f - DISTANCE, 0f)
        assertEquals(SceneOffset.Zero, hiker.velocity)
        quarry.moveTo(-40f, -10f)
        advanceFrames(100)
        hiker.assertIsAt(-40f, DISTANCE - 10f)
        hiker.velocity = SceneOffset(0f.sceneUnit, 10f.sceneUnit)
        advanceFrames(100)
        hiker.assertIsAt(-40f, DISTANCE - 10f + 10f * 100 * FRAME_SECONDS)
        assertNoFrameAllocates()
        assertEquals(0f, hiker.ends)
    }

    @Test
    fun aWanderStaysWithinItsDistanceAndPausesAtEachPoint() = playableGameTest {
        val atStart = place(Hiker.metadata, x = 200f)
        val aroundQuarry = place(Hiker.metadata, x = -200f)
        val quarry = place(Quarry.metadata, x = -200f)
        atStart.start("wanderAtStart")
        aroundQuarry.start("wanderAroundQuarry")
        var still = 0
        val pauses = mutableListOf<Int>()
        repeat(500) {
            advanceFrames()
            assertTrue(atStart.distanceTo(SceneOffset(200f.sceneUnit, 0f.sceneUnit)) <= DISTANCE + TOLERANCE)
            assertTrue(aroundQuarry.distanceTo(quarry.body.position) <= DISTANCE + TOLERANCE)
            if (atStart.velocity == SceneOffset.Zero) {
                still++
            } else {
                if (still > 0) pauses += still
                still = 0
            }
        }
        assertTrue(pauses.size > 5, "It goes on to another point after each: $pauses")
        assertTrue(pauses.all { it == PAUSE_FRAMES }, "Each pause lasts as long: $pauses")
        assertNoFrameAllocates()
        quarry.moveTo(-1000f, 0f)
        advanceFrames(200)
        assertTrue(aroundQuarry.distanceTo(quarry.body.position) <= DISTANCE + TOLERANCE, "It follows what it wanders around.")
        assertEquals(0f, atStart.ends)
    }

    @Test
    fun turningTakesTheShorterWayAndEndsFacingTheActorWithoutMoving() = playableGameTest {
        val hiker = place(Hiker.metadata)
        val quarry = place(Quarry.metadata, y = -100f)
        hiker.velocity = SceneOffset(10f.sceneUnit, 0f.sceneUnit)
        hiker.start("turn")
        advanceFrames(10)
        assertEquals(-TURN_STEP * 10, hiker.body.rotation.raw, TOLERANCE)
        assertEquals(SceneOffset(10f.sceneUnit, 0f.sceneUnit), hiker.velocity, "It turns as it moves.")
        hiker.velocity = SceneOffset.Zero
        hiker.moveTo(0f, 0f)
        advanceUntil { hiker.ends == 1f }
        assertEquals(-PI.toFloat() / 2, hiker.body.rotation.raw, TOLERANCE)
        assertEquals(0f, hiker.losses)
        quarry.moveTo(0f, 0f)
        hiker.start("turn")
        advanceFrames()
        assertEquals(2f, hiker.ends, "One right on it is faced already.")
        assertNoFrameAllocates()
    }

    @Test
    fun aPatrolWalksToItsPlacesInTurnPassingOverTheOnesThatAreGone() = playableGameTest {
        val hiker = place(Hiker.metadata)
        val quarry = place(Quarry.metadata, x = 100f, y = 100f)
        val marker = place(SceneMarker.metadata, y = 100f)
        marker.actorName = MARKER
        hiker.start("patrol")
        repeat(2) {
            advanceUntil { hiker.isAt(POINT_X, 0f) }
            advanceUntil { hiker.isAt(100f, 100f) }
            advanceUntil { hiker.isAt(0f, 100f) }
            advanceUntil { hiker.isAt(0f, 0f) }
        }
        advanceUntil { hiker.isAt(POINT_X, 0f) }
        remove(quarry, marker)
        repeat(100) {
            advanceFrames()
            assertEquals(0f, hiker.body.position.y.raw, TOLERANCE)
        }
        assertNoFrameAllocates()
        assertEquals(0f, hiker.ends, "It never ends.")
    }

    @Test
    fun slowingDownKeepsTheDirectionUntilTheActorStands() = playableGameTest {
        val hiker = place(Hiker.metadata)
        hiker.velocity = SceneOffset(30f.sceneUnit, 40f.sceneUnit)
        hiker.start("slow")
        advanceFrames()
        assertEquals(50f - STEP, hypot(hiker.velocity.x.raw, hiker.velocity.y.raw), TOLERANCE)
        assertEquals(30f / 40f, hiker.velocity.x.raw / hiker.velocity.y.raw, TOLERANCE)
        advanceFrames(9)
        assertEquals(SceneOffset.Zero, hiker.velocity)
        assertEquals(1f, hiker.ends)
        hiker.start("slow")
        advanceFrames()
        assertEquals(2f, hiker.ends, "One standing still goes on at once.")
        assertNoFrameAllocates()
    }

    @Test
    fun anActorIsSeenInViewUnlessAnotherIsInTheWay() = playableGameTest {
        val spotter = place(Spotter.metadata)
        val quarry = place(Quarry.metadata, x = 200f)
        fun sees(): Boolean {
            advanceFrames()
            return spotter.sees == 1f
        }
        assertTrue(sees())
        spotter.facing = 90f
        assertEquals(false, sees(), "It looks down.")
        spotter.facing = 30f
        assertTrue(sees(), "Within 45 degrees to either side.")
        val hedge = place(Hedge.metadata, x = 100f)
        assertEquals(false, sees())
        hedge.moveTo(100f, 30f)
        assertTrue(sees())
        hedge.moveTo(100f, 0f)
        assertEquals(false, sees())
        remove(hedge)
        assertTrue(sees())
        quarry.moveTo(301f, 0f)
        assertEquals(false, sees(), "Too far.")
        quarry.moveTo(200f, 0f)
        assertTrue(sees())
        assertNoFrameAllocates()
        quarry.order = REMOVE
        advanceFrames(2)
        assertEquals(false, sees())
        assertNoFrameAllocates()
    }

    @Test
    fun anActorMeasuresToTheNearestAndCountsThoseWithinADistance() = playableGameTest {
        val spotter = place(Spotter.metadata)
        advanceFrames()
        assertEquals(Float.MAX_VALUE, spotter.distance, "There is none.")
        assertEquals(0f, spotter.direction)
        assertEquals(0f, spotter.count)
        val near = place(Quarry.metadata, y = -30f)
        val far = place(Quarry.metadata, x = 300f)
        place(Quarry.metadata, x = 301f)
        advanceFrames()
        assertEquals(30f, spotter.distance, TOLERANCE)
        assertEquals(270f, spotter.direction, TOLERANCE)
        assertEquals(2f, spotter.count)
        assertNoFrameAllocates()
        near.order = REMOVE
        advanceFrames(2)
        assertEquals(300f, spotter.distance, TOLERANCE)
        assertEquals(0f, spotter.direction, TOLERANCE)
        assertEquals(1f, spotter.count)
        remove(far)
        advanceFrames()
        assertEquals(0f, spotter.count)
    }

    @Test
    fun theNearestBoothWithinItsReachIsOfferedAndUsed() = playableGameTest {
        val visitor = place(Visitor.metadata)
        val near = place(Booth.metadata, x = 50f).apply { sign = "Near" }
        val far = place(Booth.metadata, x = -80f).apply { sign = "Far" }
        advanceFrames(2)
        assertEquals("Near", visitor.offer)
        assertEquals(1f, near.arrivals)
        assertEquals(0f, far.arrivals)
        press(Key.E)
        advanceFrames()
        release(Key.E)
        advanceFrames()
        assertEquals(1f, near.uses)
        assertEquals(0f, far.uses)
        near.reach = 40f
        advanceFrames(2)
        assertEquals("Far", visitor.offer, "The nearest one that reaches it.")
        assertEquals(1f, near.departures)
        assertEquals(1f, far.arrivals)
        far.sign = "Sale"
        advanceFrames(2)
        assertEquals("Sale", visitor.offer)
        assertNoFrameAllocates()
        assertEquals(1f, far.arrivals, "It stays the one offered.")
        assertEquals(1f, near.departures)
    }

    @Test
    fun aBoothHearsItLeftReachByAnyWay() = playableGameTest {
        val ways = listOf<GameTest.(Visitor, Booth) -> Unit>(
            { visitor, _ -> visitor.moveTo(0f, 500f) },
            { _, booth -> booth.open = 0f },
            { _, booth -> booth.reach = 10f },
            { _, booth -> booth.order = REMOVE },
            { _, booth -> remove(booth) },
            { visitor, _ -> visitor.order = REMOVE },
            { visitor, _ -> remove(visitor) },
            { _, _ -> goToScene("Arena") },
        )
        ways.forEachIndexed { way, leave ->
            val visitor = place(Visitor.metadata)
            val booth = place(Booth.metadata, x = 50f)
            advanceFrames(2)
            assertEquals(1f, booth.arrivals, "Way $way")
            assertEquals(0f, booth.departures, "Way $way")
            leave(visitor, booth)
            advanceFrames(2)
            assertEquals(1f, booth.departures, "Way $way")
            assertNoFrameAllocates()
            assertEquals(1f, booth.departures, "Only once, way $way")
            assertEquals(1f, booth.arrivals, "Way $way")
            remove(visitor, booth)
        }
    }

    @Test
    fun aBoothClosedByTheOneLeavingReachNeverComesIntoIt() = playableGameTest {
        val visitor = place(Visitor.metadata)
        val leaving = place(Booth.metadata, x = 50f).apply { closes = 1f }
        val closed = place(Booth.metadata, x = 80f)
        advanceFrames()
        assertEquals(1f, leaving.arrivals)
        leaving.reach = 10f
        advanceFrames(2)
        assertEquals(1f, leaving.departures)
        assertEquals(0f, closed.open)
        assertEquals("", visitor.offer)
        assertNoFrameAllocates()
        assertEquals(0f, closed.arrivals)
        assertEquals(0f, closed.departures)
    }

    private fun Hiker.start(routine: String) {
        order = ROUTINES.indexOf(routine) + 1f
    }

    private val Hiker.x get() = body.position.x.raw

    private fun Hiker.distanceTo(place: SceneOffset) = hypot(place.x.raw - body.position.x.raw, place.y.raw - body.position.y.raw)

    private fun Hiker.isAt(x: Float, y: Float) = distanceTo(SceneOffset(x.sceneUnit, y.sceneUnit)) < TOLERANCE

    private fun Hiker.assertIsAt(x: Float, y: Float) = assertTrue(isAt(x, y), "At ${body.position} rather than $x, $y.")

    private fun Positionable.moveTo(x: Float, y: Float) {
        body.position = SceneOffset(x.sceneUnit, y.sceneUnit)
    }

    /**
     * Has a Rambler at [x], [y] move at [velocityX], [velocityY] towards something, and expects it to come back as fast.
     */
    private fun GameTest.assertBounces(x: Float, y: Float, velocityX: Float, velocityY: Float) {
        val rambler = place(Rambler.metadata, x = x, y = y)
        push(rambler, velocityX, velocityY)
        advanceFrames(20)
        assertEquals(SceneOffset((-velocityX + 0f).sceneUnit, (-velocityY + 0f).sceneUnit), SceneOffset((rambler.velocity.x.raw + 0f).sceneUnit, (rambler.velocity.y.raw + 0f).sceneUnit), "From $x, $y")
        remove(rambler)
    }

    private fun GameTest.push(rambler: Rambler, x: Float, y: Float) {
        rambler.pushX = x
        rambler.pushY = y
        rambler.order = 1f
        advanceFrames(2)
    }

    private companion object {
        const val SPEED = 500f
        const val POINT_X = 100f
        const val DISTANCE = 50f
        const val REMOVE = 1f
        const val STOP = 100f
        const val FRAME_SECONDS = 0.016f

        /**
         * How far a frame walks, how much it slows down, and how far it turns, in radians.
         */
        const val STEP = SPEED * FRAME_SECONDS
        const val TURN_STEP = 180f * FRAME_SECONDS * PI.toFloat() / 180f

        /**
         * How many frames walking 100 units takes, the last of them shorter, and how many a pause of 100 ms leaves the Actor
         * standing.
         */
        const val WALK_FRAMES = 13
        const val PAUSE_FRAMES = 7
        const val TOLERANCE = 0.02f

        /**
         * The name of the Marker the Hiker's routines go to, and the routines, in the order of their numbers.
         */
        const val MARKER = "camp"
        val ROUTINES = listOf("walkToPoint", "walkToQuarry", "walkToMarker", "walkToStart", "follow", "keepAway", "wanderAtStart", "wanderAroundQuarry", "turn", "patrol", "slow")

        /**
         * The routines that end once their Actor is gone.
         */
        val ENDED_BY_LOSS = listOf("walkToQuarry", "follow", "keepAway", "wanderAroundQuarry", "turn")
    }
}
