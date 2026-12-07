/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.gameTesting

import com.pandulapeter.kubriko.actor.traits.Dynamic
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.ViewportManager
import com.pandulapeter.kubriko.serialization.SerializableMetadata
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertTrue

class GameTestTimeTest {

    @Test
    fun noFramePassesBeforeTheTestAdvancesTime() = gameTest {
        val counter = FrameCounter().also { add(it) }

        assertEquals(0, counter.frames)
        assertEquals(0L, gameTimeInMilliseconds)
    }

    @Test
    fun framesLastTheFrameDuration() = gameTest(frameDurationInMilliseconds = 20) {
        val counter = FrameCounter().also { add(it) }

        advanceFrames(3)

        assertEquals(listOf(20, 20, 20), counter.deltas)
        assertEquals(60L, gameTimeInMilliseconds)
    }

    @Test
    fun advancingByATimeEndsWithAShorterFrame() = gameTest {
        val counter = FrameCounter().also { add(it) }

        advanceBy(milliseconds = 40)

        assertEquals(listOf(16, 16, 8), counter.deltas)
        assertEquals(40L, gameTimeInMilliseconds)
    }

    @Test
    fun advancingUntilAConditionStopsOnTheFrameItHolds() = gameTest {
        val counter = FrameCounter().also { add(it) }

        val elapsedTime = advanceUntil { counter.frames == 5 }

        assertEquals(80L, elapsedTime)
        assertEquals(0L, advanceUntil { true })
    }

    @Test
    fun aConditionThatNeverHoldsFailsAfterItsTimeoutOfGameTime() = gameTest {
        val counter = FrameCounter().also { add(it) }

        val failure = assertFailsWith<AssertionError> { advanceUntil(timeoutInMilliseconds = 100) { false } }

        assertTrue("100 ms of game time" in failure.message.orEmpty(), failure.message)
        assertEquals(100L, gameTimeInMilliseconds)
        assertEquals(100, counter.deltas.sum())
    }

    @Test
    fun anActorTheGameAddsDuringAFrameIsInTheSceneAfterIt() = gameTest {
        add(Spawner())

        advanceFrames()

        assertEquals(1, actors<Coin>().size)
    }

    @Test
    fun actorsTheGameAddsAsAnActorComesAndGoesAreReadRightAway() = gameTest {
        repeat(REPEATS) {
            val dropper = CoinDropper()
            add(dropper)
            assertEquals(1, actors<Coin>().size)

            remove(dropper)
            assertEquals(2, actors<Coin>().size)
            remove(*actors<Coin>().toTypedArray())
        }
    }

    @Test
    fun actorsAddedAndRemovedByTheTestAreReadRightAway() = gameTest {
        val first = Coin()
        val second = Coin()
        add(first, second)
        assertEquals(listOf(first, second), actors<Coin>())

        remove(first)

        assertEquals(second, actor<Coin>())
    }

    @Test
    fun askingForTheOneActorOfATypeFailsWithNoneOrMore() = gameTest {
        assertFailsWith<AssertionError> { actor<Coin>() }
        add(Coin(), Coin())
        val failure = assertFailsWith<AssertionError> { actor<Coin>() }
        assertTrue("found 2" in failure.message.orEmpty(), failure.message)
    }

    @Test
    fun theViewportHasTheTestsSize() = gameTest {
        val viewportManager = manager<ViewportManager>()

        assertEquals(SceneOffset((-960f).sceneUnit, (-540f).sceneUnit), viewportManager.topLeft.value)
        assertEquals(SceneOffset(960f.sceneUnit, 540f.sceneUnit), viewportManager.bottomRight.value)
    }

    @Test
    fun aSceneReplacesTheActorsInTheScene() = gameTest(
        SerializableMetadata.newSerializationManagerInstance(Tree.metadata),
    ) {
        add(Coin(), Tree(height = 1))

        loadScene("""[{"typeId":"tree","state":"5"},{"typeId":"tree","state":"7"}]""")

        assertEquals(listOf(5, 7), actors<Tree>().map { it.height })
        assertTrue(actors<Coin>().isEmpty())
    }

    @Test
    fun aGameThatAllocatesNothingPerFrameMeasuresSo() = gameTest(ActorManager.newInstance(shouldComposeLayers = false)) {
        add(FrameCounterWithoutHistory())

        val allocatedBytes = measureAllocatedBytesPerFrame()

        assertTrue(allocatedBytes < 1.0, "A frame allocated $allocatedBytes bytes.")
    }

    @Test
    fun aGameThatAllocatesEveryFrameMeasuresWhatItAllocates() = gameTest(ActorManager.newInstance(shouldComposeLayers = false)) {
        add(AllocatingActor())

        val allocatedBytes = measureAllocatedBytesPerFrame()

        assertTrue(allocatedBytes >= 64.0, "A frame allocated $allocatedBytes bytes.")
    }

    private companion object {
        const val REPEATS = 200
    }

    private class AllocatingActor : Dynamic {
        var last: LongArray? = null

        override fun update(deltaTimeInMilliseconds: Int) {
            last = LongArray(8)
        }
    }

    private class FrameCounterWithoutHistory : Dynamic {
        var frames = 0

        override fun update(deltaTimeInMilliseconds: Int) {
            frames++
        }
    }
}
