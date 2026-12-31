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

import com.example.playable.generated.Alarm
import com.example.playable.generated.Bureau
import com.example.playable.generated.Collector
import com.example.playable.generated.Crier
import com.example.playable.generated.Dud
import com.example.playable.generated.Elder
import com.example.playable.generated.Foreman
import com.example.playable.generated.GeneratedScenes
import com.example.playable.generated.Junior
import com.example.playable.generated.Listener
import com.example.playable.generated.Merchant
import com.example.playable.generated.Pebble
import com.example.playable.generated.Smith
import com.example.playable.generated.Spark
import com.example.playable.generated.Usher
import com.pandulapeter.kubriko.gameTesting.GameTest
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.StateManager
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.reflect.KMutableProperty0
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Plays the types of `EventsAndValuesTypes`: when Timers finish, who hears a custom Event, what a custom Block works out,
 * how lists change, where a child runs its parent's Event, and what each Block adding or removing Actors does.
 */
class EventsAndValuesTest {

    @Test
    fun aTimerFinishesOnceItsTimeIsOverUnlessItIsStopped() = playableGameTest {
        val alarm = place(Alarm.metadata)
        play(1, alarm::order)
        advanceFrames(TIMER_FRAMES - 1)
        assertEquals(0f, alarm.rings, "After 96 ms of the 100.")
        advanceFrames()
        assertEquals(1f, alarm.rings)
        play(1, alarm::order)
        advanceFrames(TIMER_FRAMES - 2)
        play(1, alarm::order)
        advanceFrames(TIMER_FRAMES - 2)
        assertEquals(1f, alarm.rings, "Starting it again starts it from the beginning.")
        play(3, alarm::order)
        assertNoFrameAllocates()
        assertEquals(1f, alarm.rings)
    }

    @Test
    fun aRepeatingTimerKeepsItsPaceUntilItsOwnEventStopsIt() = playableGameTest {
        val alarm = place(Alarm.metadata)
        play(2, alarm::order)
        advanceFrames(12)
        assertEquals(1f, alarm.rounds, "After 192 ms.")
        advanceFrames()
        assertEquals(2f, alarm.rounds, "After 208 ms: the second round is as much shorter as the first was longer.")
        assertNoFrameAllocates()
        assertEquals(3f, alarm.rounds)
    }

    @Test
    fun aTimerStartedByAnotherTakesItsWholeTimeWhateverTheirNames() = playableGameTest {
        val alarm = place(Alarm.metadata)
        play(4, alarm::order)
        advanceFrames(3 * TIMER_FRAMES)
        assertEquals(alarm.middleAt + TIMER_FRAMES, alarm.alphaAt)
        assertEquals(alarm.middleAt + TIMER_FRAMES, alarm.zuluAt)
        assertNoFrameAllocates()
    }

    @Test
    fun aTimerStoppedByAnotherOnTheFrameItWouldFinishDoesNot() = playableGameTest {
        val alarm = place(Alarm.metadata)
        alarm.silences = 1f
        play(5, alarm::order)
        assertNoFrameAllocates()
        assertTrue(alarm.middleAt > 0f)
        assertEquals(0f, alarm.zuluAt)
    }

    @Test
    fun aManagersTimerRunsOnlyWhileTheGameDoes() = playableGameTest {
        val bureau = manager<Bureau>()
        advanceFrames(TIMER_FRAMES + 1)
        assertEquals(1f, bureau.beats)
        manager<StateManager>().updateIsRunning(false)
        assertNoFrameAllocates()
        assertEquals(1f, bureau.beats)
        manager<StateManager>().updateIsRunning(true)
        advanceFrames(TIMER_FRAMES)
        assertEquals(2f, bureau.beats)
        assertNoFrameAllocates()
    }

    @Test
    fun aTimerAManagerStartsAsAnActorComesTakesItsWholeTime() = playableGameTest {
        val bureau = manager<Bureau>()
        place(Spark.metadata)
        advanceFrames(2 * TIMER_FRAMES)
        assertTrue(bureau.sparksAdded == 1f)
        assertEquals(bureau.sparkAt + TIMER_FRAMES, bureau.sparkRingAt)
        assertNoFrameAllocates()
    }

    @Test
    fun aCustomEventReachesWhoeverItIsSentToAtOnce() = playableGameTest {
        val crier = place(Crier.metadata)
        val near = place(Listener.metadata, x = 100f)
        val far = place(Listener.metadata, x = 300f)
        val bureau = manager<Bureau>()
        fun assertHeard(bureauCalls: Float, own: Float, nearHeard: Float, farHeard: Float, answers: Float) {
            assertEquals(listOf(bureauCalls, own, nearHeard, farHeard, answers), listOf(bureau.calls, crier.heard, near.heard, far.heard, crier.answers))
        }
        play(1, crier::order)
        assertHeard(bureauCalls = 1f, own = 2f, nearHeard = 2f, farHeard = 2f, answers = 2f)
        play(2, crier::order)
        assertHeard(bureauCalls = 1f, own = 2f, nearHeard = 7f, farHeard = 7f, answers = 4f)
        play(3, crier::order)
        assertHeard(bureauCalls = 1f, own = 2f, nearHeard = 12f, farHeard = 7f, answers = 5f)
        play(4, crier::order)
        assertHeard(bureauCalls = 1f, own = 7f, nearHeard = 12f, farHeard = 7f, answers = 5f)
        play(5, crier::order)
        assertHeard(bureauCalls = 1f, own = 7f, nearHeard = 12f, farHeard = 12f, answers = 6f)
        assertNoFrameAllocates()
        assertHeard(bureauCalls = 1f, own = 7f, nearHeard = 12f, farHeard = 12f, answers = 6f)
    }

    @Test
    fun aCustomBlockGivesTheResultTheFirstResultBlockReachedWorksOut() = playableGameTest {
        val merchant = place(Merchant.metadata)
        merchant.coins = 20f
        advanceFrames()
        assertEquals(40f, merchant.twice)
        assertEquals(14f, merchant.defaults, "A parameter left out has its initial value.")
        assertEquals("sad", merchant.feels)
        assertEquals(0f, merchant.riches)
        merchant.coins = 60f
        advanceFrames()
        assertEquals(100f, merchant.twice)
        assertEquals("glad", merchant.feels)
        assertEquals(1f, merchant.riches)
        assertNoFrameAllocates()
        assertEquals(14f, merchant.defaults, "Its local value starts over with each run.")
    }

    @Test
    fun eachListChangeLeavesTheListItSays() = playableGameTest {
        val collector = place(Collector.metadata)
        fun change(order: Int, coins: List<Float>, things: List<String>) {
            play(order, collector::order)
            assertEquals(coins, collector.coins)
            assertEquals(things, collector.things)
            assertEquals(things.size.toFloat(), collector.count)
            assertEquals(coins.getOrNull(1) ?: 0f, collector.second)
            assertEquals(things.getOrNull(1).orEmpty(), collector.lastThing)
            assertEquals(if (collector.coin in coins) 1f else 0f, collector.hasCoin)
            assertEquals(if (collector.thing in things) 1f else 0f, collector.hasThing)
        }
        collector.coin = 1f
        collector.thing = "key"
        change(ADD, listOf(1f, 2f, 1f), listOf("key", "key"))
        change(REMOVE, listOf(2f, 1f), listOf("key"))
        change(REMOVE, listOf(2f), emptyList())
        change(REMOVE, listOf(2f), emptyList())
        collector.coin = 3f
        collector.thing = "map"
        change(ADD, listOf(2f, 3f), listOf("map"))
        collector.thing = "lamp"
        change(ADD, listOf(2f, 3f, 3f), listOf("map", "lamp"))
        assertNoFrameAllocates()
        change(REMOVE_FIRST, listOf(3f, 3f), listOf("lamp"))
        change(REMOVE_LAST, listOf(3f), emptyList())
        change(REMOVE_LAST, emptyList(), emptyList())
        change(REMOVE_FIRST, emptyList(), emptyList())
        change(ADD, listOf(3f), listOf("lamp"))
        change(CLEAR, emptyList(), emptyList())
        assertEquals(listOf(1f, 2f), place(Collector.metadata).coins, "Another starts with its own.")
    }

    @Test
    fun aChildRunsItsParentsEventOnlyWhereItsBlocksSaySo() = playableGameTest {
        val elder = unplaced(Elder.metadata)
        val junior = unplaced(Junior.metadata)
        placeTogether(elder, junior)
        play(1, place(Crier.metadata)::order)
        assertEquals(listOf("elder"), elder.steps)
        assertEquals(listOf("before", "elder", "after"), junior.steps)
        assertNoFrameAllocates()
        assertTrue(elder.ticks > 0f)
        assertEquals(0f, junior.ticks, "Its own Event takes the place of its parent's.")
        assertEquals(elder.ticks, junior.ownTicks)
        junior.isRemoved = true
        assertEquals(listOf("before", "elder", "after", "elder leaves", "junior leaves"), junior.steps)
    }

    @Test
    fun anAddedActorStandsWhereItIsPutWithTheValuesItIsGiven() = playableGameTest {
        val smith = place(Smith.metadata, x = 1000f, y = 100f)
        val bureau = manager<Bureau>()
        fun added(order: Int): Spark {
            val before = actors<Spark>()
            play(order, smith::order)
            advanceFrames()
            return (actors<Spark>() - before.toSet()).single()
        }
        added(1).assertIsAt(1500f, 105f)
        added(2).assertIsAt(500f, 5f)
        added(3).assertIsAt(1500f, 100f)
        val hot = added(4)
        assertEquals(3f, hot.heat)
        assertEquals(3f, hot.bornAt, "It has them before its added Event runs.")
        assertEquals(listOf(1f, 1f, 1f, 3f), actors<Spark>().map { it.bornAt })
        smith.kind = ""
        play(3, smith::order)
        assertEquals(4, actors<Spark>().size, "No type is none to add.")
        advanceFrames()
        assertEquals(4f, bureau.sparksAdded)
        assertNoFrameAllocates()
    }

    @Test
    fun everyBlockRemovingAnActorDoesSoOnce() = playableGameTest {
        val bureau = manager<Bureau>()
        val ways = listOf<GameTest.(Spark) -> Unit>(
            { play(1, it::order) },
            {
                play(2, it::order)
                advanceFrames(TIMER_FRAMES - 2)
                assertEquals(listOf(it), actors<Spark>(), "It is still fading.")
                advanceFrames(2)
            },
            {
                val smith = place(Smith.metadata, x = 1000f)
                play(6, smith::order)
                remove(smith)
            },
            {
                val smith = place(Smith.metadata)
                advanceFrames(2)
                remove(smith)
            },
        )
        ways.forEachIndexed { way, removeSpark ->
            val spark = place(Spark.metadata)
            advanceFrames(2)
            assertEquals(way.toFloat(), bureau.farewells)
            removeSpark(spark)
            advanceFrames(2)
            assertEquals(emptyList(), actors<Spark>(), "Way $way")
            assertTrue(spark.isRemoved)
            assertEquals(way + 1f, bureau.farewells, "Way $way")
            assertEquals(way + 1f, bureau.sparksRemoved, "Way $way")
        }
        assertNoFrameAllocates()
    }

    @Test
    fun anActorRemovingItselfAsItIsAddedComesAndGoes() = playableGameTest {
        play(5, place(Smith.metadata)::order)
        advanceFrames(3)
        val bureau = manager<Bureau>()
        assertEquals(emptyList(), actors<Dud>())
        assertEquals(1f, bureau.dudsAdded)
        assertEquals(1f, bureau.dudsRemoved)
        assertEquals(1f, bureau.farewells)
        assertNoFrameAllocates()
    }

    @Test
    fun goingToASceneAndRestartingItReplaceEveryActorWithoutTheirRemovedEvents() = playableGameTest {
        goToScene("Arena")
        val bureau = manager<Bureau>()
        listOf(1, 2).forEach { order ->
            val spark = place(Spark.metadata, x = 500f)
            val pebble = actor<Pebble>()
            val sceneChanges = manager<GeneratedScenes>().sceneChanges
            play(order, place(Usher.metadata)::order)
            advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { manager<GeneratedScenes>().sceneChanges > sceneChanges && actors<Pebble>().singleOrNull().let { it != null && it !== pebble } }
            advanceFrames(2)
            assertTrue(spark.isRemoved)
            assertEquals(emptyList(), actors<Spark>())
            assertEquals(emptyList(), actors<Usher>())
            assertEquals(if (order == 1) "Arena" else "Field", manager<GeneratedScenes>().shownScene)
            assertNoFrameAllocates()
        }
        assertEquals(2f, bureau.sparksAdded)
        assertEquals(0f, bureau.sparksRemoved)
        assertEquals(0f, bureau.farewells)
    }

    /**
     * Has an Actor run the Blocks its [order] Property tells apart by [number], and plays the frame they run on.
     */
    @Test
    fun aParentsEventRunForOtherActorsStillActsOnTheOneItIsAbout() = playableGameTest {
        val touched = place(Spark.metadata, x = 500f)
        val far = listOf(place(Spark.metadata, x = 1_000f), place(Spark.metadata, x = 1_500f))
        place(Foreman.metadata, x = 500f)
        advanceFrames(5)
        assertTrue(touched.isRemoved)
        assertEquals(listOf(false, false), far.map { it.isRemoved })
        assertNoFrameAllocates()
    }

    private fun GameTest.play(number: Int, order: KMutableProperty0<Float>) {
        order.set(number.toFloat())
        advanceFrames()
    }

    private fun Spark.assertIsAt(x: Float, y: Float) = assertEquals(SceneOffset(x.sceneUnit, y.sceneUnit), body.position)

    private companion object {

        /**
         * How many frames a Timer of 100 ms takes, from the one after it was started.
         */
        const val TIMER_FRAMES = 7

        /**
         * The Collector's orders, one for each change of a list.
         */
        const val ADD = 1
        const val REMOVE = 2
        const val REMOVE_FIRST = 3
        const val REMOVE_LAST = 4
        const val CLEAR = 5
    }
}
