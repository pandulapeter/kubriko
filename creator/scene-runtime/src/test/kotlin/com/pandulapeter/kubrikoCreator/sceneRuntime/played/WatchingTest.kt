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

import com.example.playable.generated.Census
import com.example.playable.generated.Fighter
import com.example.playable.generated.GeneratedScenes
import com.example.playable.generated.Lookout
import com.example.playable.generated.Pebble
import com.example.playable.generated.Seeker
import com.example.playable.words.Horizon
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.gameTesting.GameTest
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.manager.ActorManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Plays the types of `WatchingTypes`: if Blocks running only as their condition becomes true, afresh in a new Scene, and
 * ones checking it every so often, keeping their answer in between.
 */
class WatchingTest {

    @Test
    fun aWatchingIfRunsOnceEachTimeItsConditionBecomesTrueAndItsElseOnEveryOtherFrame() = playableGameTest {
        val fighter = place(Fighter.metadata)
        advanceFrames(3)
        assertEquals(0f, fighter.falls)
        assertEquals(3f, fighter.stands)
        fighter.hp = 0f
        advanceFrames()
        assertEquals(1f, fighter.falls)
        assertEquals(3f, fighter.stands)
        advanceFrames(5)
        assertEquals(1f, fighter.falls)
        assertEquals(8f, fighter.stands)
        fighter.hp = 10f
        advanceFrames()
        fighter.hp = 0f
        advanceFrames()
        assertEquals(2f, fighter.falls)
        assertNoFrameAllocates()
        assertEquals(2f, fighter.falls)
    }

    @Test
    fun aConditionTrueFromTheStartBecomesTrueOnTheFirstFrame() = playableGameTest {
        val fighter = place(Fighter.metadata)
        fighter.hp = 0f
        advanceFrames()
        assertEquals(1f, fighter.falls)
        assertEquals(1f, fighter.rareFalls)
        assertNoFrameAllocates()
        assertEquals(1f, fighter.falls)
        assertEquals(1f, fighter.rareFalls)
    }

    @Test
    fun oneInASectionComparesWithTheLastFrameTheSectionRan() = playableGameTest {
        val fighter = place(Fighter.metadata)
        fighter.hp = 0f
        advanceFrames(3)
        assertEquals(0f, fighter.waryFalls)
        fighter.wariness = 1f
        advanceFrames()
        assertEquals(1f, fighter.waryFalls, "The first time it runs.")
        fighter.wariness = 0f
        advanceFrames()
        fighter.hp = 10f
        advanceFrames()
        fighter.hp = 0f
        fighter.wariness = 1f
        advanceFrames()
        assertEquals(1f, fighter.waryFalls, "It was true when the section last ran.")
        assertNoFrameAllocates()
        assertEquals(1f, fighter.waryFalls)
    }

    @Test
    fun aRareCheckKeepsItsAnswerUntilItsNext() = playableGameTest {
        val fighter = place(Fighter.metadata)
        // The first check is on the first frame, the second at random within the cadence, and each after that a cadence later.
        advanceFrames(1 + CADENCE_FRAMES)
        fighter.hp = 0f
        val framesUntilDown = framesUntil { fighter.downs > 0f }
        assertTrue(framesUntilDown <= CADENCE_FRAMES, "Checked only after $framesUntilDown frames.")
        assertEquals(1f, fighter.rareFalls)
        fighter.hp = 10f
        val ups = fighter.ups
        val rareStands = fighter.rareStands
        advanceFrames(CADENCE_FRAMES - 2)
        assertEquals(CADENCE_FRAMES - 1f, fighter.downs, "The answer holds, though the condition doesn't.")
        assertEquals(ups, fighter.ups)
        assertEquals(1f, fighter.rareFalls)
        assertEquals(rareStands + CADENCE_FRAMES - 2, fighter.rareStands)
        advanceFrames(2)
        assertTrue(fighter.ups > ups)
        fighter.hp = 0f
        advanceFrames(CADENCE_FRAMES + 1)
        assertEquals(2f, fighter.rareFalls)
        assertNoFrameAllocates()
    }

    @Test
    fun anExpensiveFunctionIsAskedEveryQuarterOfASecond() = playableGameTest {
        val horizon = manager<Horizon>()
        horizon.hasShip = true
        val lookout = place(Lookout.metadata)
        advanceFrames()
        assertEquals(1, horizon.looks)
        advanceBy(10_000)
        assertTrue(horizon.looks in 40..42, "Asked ${horizon.looks} times in ten seconds.")
        assertEquals(626f, lookout.sightings, "On every frame its answer held.")
        assertNoFrameAllocates()
    }

    @Test
    fun aManagerTypeWatchesAfreshInANewScene() = playableGameTest {
        val census = manager<Census>()
        census.level = 1f
        advanceFrames(2)
        assertEquals(1f, census.starts)
        assertEquals(1f, census.clearings, "There are no Pebbles without a Scene.")
        goToScene(ARENA)
        advanceFrames(2)
        assertEquals(1f, census.arrivals)
        assertEquals(1f, census.rareArrivals, "A new Scene is checked on every frame at first.")
        assertEquals(2f, census.starts, "What was true in the last Scene becomes true again in the next.")
        goToScene(FIELD)
        advanceFrames(2)
        assertEquals(2f, census.arrivals)
        assertEquals(2f, census.rareArrivals)
        assertEquals(3f, census.starts)
        assertEquals(1f, census.clearings)
        assertNoFrameAllocates()
        assertEquals(2f, census.arrivals)
        assertEquals(3f, census.starts)
    }

    @Test
    fun theLastSceneHavingNoneOfATypeNeverCountsInTheNext() = playableGameTest {
        val census = manager<Census>()
        advanceFrames()
        assertEquals(1f, census.clearings)
        val holdup = Holdup(census)
        kubriko.get<ActorManager>().add(holdup)
        goToSceneHeldUp(ARENA, holdup)
        assertEquals(1f, census.clearings)
        assertEquals(1f, census.arrivals)
        assertNoFrameAllocates()
    }

    @Test
    fun whatTheActorsOfANewSceneBeingThereRunsFindsThem() = playableGameTest {
        val census = manager<Census>()
        advanceFrames()
        val holdup = Holdup(census)
        kubriko.get<ActorManager>().add(holdup)
        goToSceneHeldUp(ARENA, holdup, addedLast = Straggler(census))
        assertEquals(1f, census.arrivals)
        assertEquals(1f, census.met)
        assertNoFrameAllocates()
    }

    @Test
    fun anActorKotlinKeepsAcrossASceneChangeCountsInTheNextScene() = playableGameTest {
        val census = manager<Census>()
        goToScene(ARENA)
        val kept = place(Pebble.metadata, x = 700f)
        advanceFrames()
        val clearings = census.clearings
        val holdup = Holdup(census)
        kubriko.get<ActorManager>().add(holdup)
        goToSceneHeldUp(FIELD, holdup, addedLast = kept)
        assertTrue(kept in actors<Pebble>())
        remove(actors<Pebble>().single { it !== kept })
        advanceFrames(2)
        assertEquals(clearings, census.clearings, "The one kept is still there.")
        remove(kept)
        advanceFrames(2)
        assertEquals(clearings + 1f, census.clearings)
        assertNoFrameAllocates()
    }

    @Test
    fun aSceneChangeNeverLooksAsThoughTheActorsOfATypeWereGone() = playableGameTest {
        val census = manager<Census>()
        goToScene(ARENA)
        val seeker = place(Seeker.metadata)
        val holdup = Holdup(census)
        advanceFrames()
        val clearings = census.clearings
        val emptyFrames = census.emptyFrames
        kubriko.get<ActorManager>().add(holdup)
        goToSceneHeldUp(FIELD, holdup)
        assertEquals(clearings, census.clearings)
        assertEquals(emptyFrames, census.emptyFrames)
        assertEquals(0f, seeker.emptyFrames)
        assertEquals(2f, census.arrivals)
        remove(actor<Pebble>())
        advanceFrames()
        assertEquals(clearings + 1f, census.clearings, "Its own Actor being removed counts.")
        assertNoFrameAllocates()
    }

    @Test
    fun nothingBecomesTrueBeforeTheFirstSceneIsThere() = playableGameTest(firstScene = ARENA) {
        val census = manager<Census>()
        census.level = 1f
        advanceFrames(3)
        awaitScene(ARENA)
        advanceFrames(2)
        assertEquals(0f, census.clearings)
        assertEquals(0f, census.emptyFrames, "A plain if finds none only in a Scene.")
        assertEquals(1f, census.arrivals)
        assertEquals(1f, census.starts)
        assertNoFrameAllocates()
    }

    @Test
    fun aFirstSceneThatCantBeLoadedLeavesTheGameWatching() = playableGameTest(firstScene = "Absent") {
        val census = manager<Census>()
        advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { census.clearings > 0f }
        assertNoFrameAllocates()
        assertEquals(1f, census.clearings)
    }

    private fun GameTest.framesUntil(condition: () -> Boolean): Int = (advanceUntil(condition = condition) / frameDurationInMilliseconds).toInt()

    /**
     * Goes to [scene] with frames played in the middle of the change, while [holdup], just added, keeps Kubriko from
     * replacing the Actors, as frames may be in a game. They are played in one go, since the test kit waits for Kubriko
     * after every frame of its usual ones. [addedLast] is added after the Scene's Actors, in the same batch.
     */
    private fun GameTest.goToSceneHeldUp(scene: String, holdup: Holdup, addedLast: Actor? = null) {
        val scenes = manager<GeneratedScenes>()
        val sceneChanges = scenes.sceneChanges
        while (!holdup.isHolding) Thread.onSpinWait()
        scenes.goTo(scene)
        while (scenes.sceneChanges == sceneChanges) Thread.onSpinWait()
        // Does nothing but wait for the lock the change is queued under, so all of it is queued once this returns.
        scenes.goTo(scene)
        addedLast?.let { kubriko.get<ActorManager>().add(it) }
        measureAllocatedBytesPerFrame(warmUpFrames = 0, measuredFrames = FRAMES_OF_A_CHANGE)
        assertTrue(holdup.isDone, "Frames were played in both halves of the change.")
        awaitScene(scene)
        advanceFrames(2)
    }

    /**
     * Holds up Kubriko's thread in the Scene change that follows its being added: before the old Actors are removed, and
     * again as it is removed among them, each until [census] counted [HELD_FRAMES] frames of the change.
     */
    private class Holdup(private val census: Census) : Actor {

        @Volatile
        var isHolding = false
            private set

        @Volatile
        var isDone = false
            private set

        private var isHeldBefore = false

        override fun onAdded(kubriko: Kubriko) {
            val scenes = kubriko.get<GeneratedScenes>()
            val sceneChanges = scenes.sceneChanges
            isHolding = true
            isHeldBefore = holdUntil { scenes.sceneChanges != sceneChanges } && census.holdFrames()
        }

        override fun onRemoved() {
            isDone = isHeldBefore && census.holdFrames()
        }
    }

    /**
     * Holds up Kubriko's thread as it is added, after the Scene's Actors were and before its lists have any of them.
     */
    private class Straggler(private val census: Census) : Actor {
        override fun onAdded(kubriko: Kubriko) {
            census.holdFrames()
        }
    }

    private companion object {
        const val ARENA = "Arena"
        const val FIELD = "Field"

        /**
         * The most frames of 16 ms between two checks made every `WatchingTypes.CADENCE_SECONDS`.
         */
        const val CADENCE_FRAMES = 32
        const val HELD_FRAMES = 20
        const val FRAMES_OF_A_CHANGE = 50_000

        /**
         * Holds up the thread it is called on until [HELD_FRAMES] frames were counted, and says whether they were.
         */
        fun Census.holdFrames(): Boolean {
            val held = frames
            return holdUntil { frames >= held + HELD_FRAMES }
        }

        fun holdUntil(condition: () -> Boolean): Boolean {
            val giveUp = TimeSource.Monotonic.markNow() + 2.seconds
            while (!condition() && giveUp.hasNotPassedNow()) Thread.onSpinWait()
            return condition()
        }
    }
}
