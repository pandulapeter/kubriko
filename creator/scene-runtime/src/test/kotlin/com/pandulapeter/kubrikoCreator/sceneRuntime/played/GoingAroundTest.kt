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
import com.example.playable.generated.Boulder
import com.example.playable.generated.Courier
import com.example.playable.generated.Keeper
import com.example.playable.generated.Pilgrim
import com.example.playable.generated.Specter
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.actor.traits.Positionable
import com.pandulapeter.kubriko.gameTesting.GameTest
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.ViewportManager
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Plays solid Actors going around others (`GoingAroundTypes`).
 */
class GoingAroundTest {

    @Test
    fun aWalkGoesAroundAWallAndEndsAtItsPlace() = playableGameTest {
        wall(100f, -300f, 140f, 100f)
        val courier = place(Courier.metadata).walkingTo(300f, 0f)
        advanceUntil { courier.y > 110f }
        advanceUntil { courier.arrivals == 1f }
        assertAt(300f, 0f, courier)
        courier.walkingTo(0f, 0f)
        assertNoFrameAllocates()
        advanceUntil { courier.arrivals == 2f }
        assertAt(0f, 0f, courier)
    }

    @Test
    fun aWalkGoesThroughAGapJustWideEnoughButNotOneJustTooNarrow() {
        listOf(40.5f to true, 39.5f to false).forEach { (gap, fits) ->
            playableGameTest {
                room(gap)
                val courier = place(Courier.metadata).walkingTo(400f, 0f)
                advanceUntil { courier.arrivals == 1f }
                if (fits) assertAt(400f, 0f, courier) else assertTrue(courier.x in INSIDE - SIZE / 2..INSIDE, "It is at ${courier.x}, ${courier.y}.")
            }
        }
    }

    @Test
    fun aWalkToAPlaceInsideASolidActorEndsBesideIt() = playableGameTest {
        place(Boulder.metadata, x = 300f)
        val courier = place(Courier.metadata).walkingTo(300f, 0f)
        advanceUntil { courier.arrivals == 1f }
        assertAt(300f - SIZE, 0f, courier, tolerance = 0.5f)
    }

    @Test
    fun aFollowerWaitsWhereNoWayLeadsOnAndGoesOnOnceTheDoorIsOpen() = playableGameTest {
        room(gap = SIZE + 4f)
        val door = wall(INSIDE, -22f, INSIDE + 40f, 22f)
        place(Arrow.metadata, x = 500f)
        val courier = place(Courier.metadata).ordered(2f)
        advanceBy(3_000)
        assertAt(INSIDE - SIZE / 2, 0f, courier, tolerance = 0.5f)
        assertNoFrameAllocates()
        remove(door)
        advanceUntil { courier.x > 449f }
        advanceBy(200)
        assertAt(500f - FOLLOWING_DISTANCE, 0f, courier, tolerance = 0.5f)
    }

    @Test
    fun aFollowerGoesAroundAWallAfterAnActorThatMoves() = playableGameTest {
        wall(100f, -100f, 140f, 300f)
        val arrow = place(Arrow.metadata, x = 300f, y = 200f)
        val courier = place(Courier.metadata, y = 200f).ordered(2f)
        advanceBy(500)
        arrow.pushX = 50f
        arrow.order = 1f
        advanceBy(4_000)
        assertTrue(courier.distanceTo(arrow) <= FOLLOWING_DISTANCE + 1f, "It is at ${courier.x}, ${courier.y}.")
    }

    @Test
    fun aSolidActorCrossingTheWayOnlyHoldsAWalkUp() = playableGameTest {
        val pilgrim = place(Pilgrim.metadata, x = 150f, y = -60f)
        pilgrim.pushY = 40f
        pilgrim.order = 1f
        val courier = place(Courier.metadata).walkingTo(300f, 0f)
        advanceUntil { courier.arrivals == 1f }
        assertAt(300f, 0f, courier)
    }

    @Test
    fun oneThatIsNotSolidWalksStraightThrough() = playableGameTest {
        wall(100f, -300f, 140f, 100f)
        val specter = place(Specter.metadata).apply {
            goalX = 300f
            order = 1f
        }
        while (specter.arrivals == 0f) {
            advanceFrames()
            assertEquals(0f, specter.y)
        }
        assertAt(300f, 0f, specter)
    }

    @Test
    fun aWanderOnlyGoesWhereItFits() = playableGameTest {
        // Half of where it wanders is behind the wall, and it can't get into it.
        wall(-400f, 20.5f, 400f, 400f)
        val courier = place(Courier.metadata).ordered(3f)
        val rests = HashSet<SceneOffset>()
        repeat(1_500) {
            val before = courier.body.position
            advanceFrames()
            if (courier.body.position == before) rests += before
        }
        assertTrue(rests.size > 8, "It rested at $rests.")
        rests.forEach { assertTrue(hypot(it.x.raw, it.y.raw) <= WANDERING_DISTANCE + 0.1f && it.y.raw <= 0.6f, "It rested at $it.") }
        assertNoFrameAllocates()
    }

    @Test
    fun aPatrolGoesAroundAWallBothWays() = playableGameTest {
        wall(100f, -300f, 140f, 100f)
        val courier = place(Courier.metadata).walkingTo(300f, 0f, order = 4f)
        repeat(2) {
            advanceUntil { courier.distanceTo(300f, 0f) < 0.1f }
            advanceUntil { courier.distanceTo(0f, 0f) < 0.1f }
        }
        assertNoFrameAllocates()
    }

    @Test
    fun keepingAwayGoesStraight() = playableGameTest {
        wall(100f, -300f, 140f, 300f)
        place(Arrow.metadata, x = -50f)
        val courier = place(Courier.metadata).ordered(5f)
        advanceBy(3_000)
        assertAt(100f - SIZE / 2, 0f, courier, tolerance = 0.1f)
    }

    @Test
    fun aSquareGetsItsCornersAroundAWall() = playableGameTest {
        wall(80f, -300f, 120f, 100f)
        val pilgrim = place(Pilgrim.metadata).apply { order = 3f }
        // It is 370 units at 500 a second.
        advanceBy(1_000)
        assertEquals(1f, pilgrim.arrivals, "It is at ${pilgrim.x}, ${pilgrim.y}.")
        assertAt(WALK_X, 0f, pilgrim)
    }

    @Test
    fun aLongOneGoesStraightIntoWhereOnlyItsOwnShapeFits() = playableGameTest {
        wall(60f, -200f, 400f, -21f)
        wall(60f, 21f, 400f, 200f)
        val pilgrim = pilgrim(width = 80f, height = 40f)
        advanceUntil { pilgrim.arrivals == 1f }
        assertAt(WALK_X, 0f, pilgrim)
    }

    @Test
    fun oneThatStaysInsideTheSceneGoesAroundInsideIt() = playableGameTest {
        // The Scene ends below the wall, where the way around it would be shorter.
        val bottom = manager<ViewportManager>().bottomRight.value.y.raw
        wall(100f, bottom - 400f, 140f, bottom - 30f)
        val keeper = Keeper.State(body = BoxBody(initialPosition = SceneOffset(0f.sceneUnit, (bottom - 60f).sceneUnit), initialSize = SceneSize(SIZE.sceneUnit, SIZE.sceneUnit)), goalX = 300f, goalY = bottom - 60f)
            .restore().also { add(it) }
        advanceUntil { keeper.arrivals == 1f }
        assertAt(300f, bottom - 60f, keeper)
    }

    @Test
    fun aLongOneThatIsStoppedOnItsLastStretchEndsThere() = playableGameTest {
        // A corner it would reach into by less than what it slides past, but head on.
        wall(120f, -200f, 160f, -12f)
        wall(120f, 60f, 160f, 200f)
        wall(-200f, -240f, 160f, -200f)
        wall(-200f, 200f, 160f, 240f)
        wall(-240f, -240f, -200f, 240f)
        val pilgrim = pilgrim(width = 80f, height = 40f)
        advanceUntil { pilgrim.arrivals == 1f }
        assertTrue(pilgrim.x > 70f, "It is at ${pilgrim.x}, ${pilgrim.y}.")
    }

    @Test
    fun aPatrolLeavesASlotOnlyItsOwnShapeFitsIntoForAPlaceBehindAWall() = playableGameTest {
        slot()
        wall(80f, -60f, 100f, 60f)
        val courier = longCourier().walkingTo(280f, 0f, order = 4f)
        repeat(2) {
            advanceUntil { courier.distanceTo(280f, 0f) < 0.1f }
            advanceUntil { courier.distanceTo(0f, 0f) < 0.1f }
        }
    }

    @Test
    fun aPatrolLeavesASlotWithSomethingBesideItsMouth() = playableGameTest {
        slot()
        val courier = longCourier().walkingTo(280f, 0f, order = 4f)
        advanceUntil { courier.x > 250f }
        wall(150f, 25f, 170f, 45f)
        // Straight back is closed too.
        wall(60f, -60f, 80f, 60f)
        advanceUntil { courier.distanceTo(0f, 0f) < 0.1f }
    }

    @Test
    fun oneThatLeftASlotDoesNotGoBackInWhileItsWayIsLookedFor() = playableGameTest {
        slot()
        wall(500f, -21f, 520f, 21f)
        val courier = longCourier().walkingTo(280f, 0f)
        advanceUntil { courier.arrivals == 1f }
        // Looking for a way to a place walled in all around takes long, so the turn of the first one comes late.
        wall(-300f, 2_900f, 300f, 2_920f)
        wall(-300f, 3_080f, 300f, 3_100f)
        wall(-300f, 2_900f, -280f, 3_100f)
        wall(280f, 2_900f, 300f, 3_100f)
        repeat(4) { place(Courier.metadata, x = it * 100f, y = 1_500f).walkingTo(0f, 3_000f) }
        courier.walkingTo(700f, 0f)
        advanceUntil { courier.x < 167f }

        advanceUntil {
            assertFalse(courier.x in 180f..500f && abs(courier.y) < 21f, "It went back in to ${courier.x}, ${courier.y}.")
            courier.arrivals == 2f
        }

        assertAt(700f, 0f, courier)
    }

    @Test
    fun aFollowerGoesOnThroughASlotOnlyItsOwnShapeFitsIntoOnceItIsOpen() = playableGameTest {
        slot()
        val door = wall(200f, -21f, 220f, 21f)
        place(Arrow.metadata, x = 350f)
        val courier = longCourier().ordered(2f)
        advanceBy(4_000)
        assertTrue(courier.x < 165f, "It is at ${courier.x}, ${courier.y}.")
        remove(door)
        advanceBy(4_000)
        assertAt(350f - FOLLOWING_DISTANCE, 0f, courier, tolerance = 0.5f)
    }

    @Test
    fun oneWhoseSpeedIsZeroForAWhileIsNotThere() = playableGameTest {
        slot()
        val courier = longCourier().walkingTo(350f, 0f)
        advanceUntil { courier.x > 200f }
        courier.speed = 0f
        advanceBy(1_000)
        assertEquals(0f, courier.arrivals)
        courier.speed = 300f
        advanceUntil { courier.arrivals == 1f }
        assertAt(350f, 0f, courier)
    }

    @Test
    fun oneThatGrewGoesAroundByItsNewSize() = playableGameTest {
        room(gap = 60f)
        val pilgrim = place(Pilgrim.metadata, x = -50f)
        pilgrim.order = 4f
        advanceBy(200)
        // Wide enough before, too narrow now.
        pilgrim.order = 3f
        advanceUntil { pilgrim.arrivals == 1f }
        assertTrue(pilgrim.x <= INSIDE - 39f, "It is at ${pilgrim.x}, ${pilgrim.y}.")
    }

    /**
     * Walls around where the Actors start, with a [gap] on the right, where they are [INSIDE] away.
     */
    private fun GameTest.room(gap: Float) {
        wall(INSIDE, -200f, INSIDE + 40f, -gap / 2)
        wall(INSIDE, gap / 2, INSIDE + 40f, 200f)
        wall(-200f, -240f, INSIDE + 40f, -200f)
        wall(-200f, 200f, INSIDE + 40f, 240f)
        wall(-240f, -240f, -200f, 240f)
    }

    /**
     * A way in from x 200 on, just high enough for the [longCourier].
     */
    private fun GameTest.slot() {
        wall(200f, -200f, 600f, -21f)
        wall(200f, 21f, 600f, 200f)
    }

    private fun GameTest.longCourier() =
        Courier.State(body = BoxBody(initialSize = SceneSize(80f.sceneUnit, 40f.sceneUnit))).restore().also { add(it) }

    private fun GameTest.wall(left: Float, top: Float, right: Float, bottom: Float): Boulder {
        val body = BoxBody(
            initialPosition = SceneOffset(((left + right) / 2).sceneUnit, ((top + bottom) / 2).sceneUnit),
            initialSize = SceneSize((right - left).sceneUnit, (bottom - top).sceneUnit),
        )
        return Boulder.State(body = body).restore().also { add(it) }
    }

    /**
     * One walking to [WALK_X].
     */
    private fun GameTest.pilgrim(width: Float, height: Float) =
        Pilgrim.State(body = BoxBody(initialSize = SceneSize(width.sceneUnit, height.sceneUnit))).restore().also {
            add(it)
            it.order = 3f
        }

    private fun Courier.walkingTo(x: Float, y: Float, order: Float = 1f) = apply {
        goalX = x
        goalY = y
        ordered(order)
    }

    private fun Courier.ordered(number: Float) = apply { order = number }

    private fun assertAt(x: Float, y: Float, actor: Positionable, tolerance: Float = 0.02f) =
        assertTrue(actor.distanceTo(x, y) <= tolerance, "It is at ${actor.x}, ${actor.y} rather than $x, $y.")

    private fun Positionable.distanceTo(x: Float, y: Float) = hypot(this.x - x, this.y - y)
    private fun Positionable.distanceTo(other: Positionable) = distanceTo(other.x, other.y)
    private val Positionable.x get() = body.position.x.raw
    private val Positionable.y get() = body.position.y.raw

    private companion object {
        const val SIZE = 40f
        const val INSIDE = 200f
        const val WALK_X = 200f
        const val FOLLOWING_DISTANCE = 50f
        const val WANDERING_DISTANCE = 100f
    }
}
