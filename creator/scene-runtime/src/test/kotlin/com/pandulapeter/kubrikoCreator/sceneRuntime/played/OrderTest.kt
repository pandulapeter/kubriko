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
import com.example.playable.generated.Angler
import com.example.playable.generated.Banner
import com.example.playable.generated.Beacon
import com.example.playable.generated.Belfry
import com.example.playable.generated.Bellman
import com.example.playable.generated.Bellringer
import com.example.playable.generated.Bugler
import com.example.playable.generated.Cashier
import com.example.playable.generated.Coin
import com.example.playable.generated.Eavesdropper
import com.example.playable.generated.Fledgling
import com.example.playable.generated.GeneratedActorTypes
import com.example.playable.generated.GeneratedProgress
import com.example.playable.generated.GeneratedScenes
import com.example.playable.generated.GeneratedStarts
import com.example.playable.generated.Hatchling
import com.example.playable.generated.Klutz
import com.example.playable.generated.KubrikoWiring
import com.example.playable.generated.Mayfly
import com.example.playable.generated.Mirage
import com.example.playable.generated.Registrar
import com.example.playable.generated.Swift
import com.example.playable.generated.Tent
import com.example.playable.generated.Till
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.traits.Dynamic
import com.pandulapeter.kubriko.gameTesting.gameTest
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.StateManager
import com.pandulapeter.kubriko.sceneEditor.EditableMetadata
import kotlin.concurrent.thread
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Plays what the Actors of `OrderTypes` do as they start, beside the frames.
 */
class OrderTest {

    @Test
    fun whatAnActorSendsAsItStartsReachesTheActorsAddedWithIt() = playableGameTest {
        val first = unplaced(Eavesdropper.metadata)
        val last = unplaced(Eavesdropper.metadata)
        placeTogether(first, unplaced(Bugler.metadata), unplaced(Bellringer.metadata), last)
        listOf(first, last).forEach {
            assertEquals(1f, it.blows, "Sent by an added Event.")
            assertEquals(1f, it.rings, "Sent by the started Event of the state an Actor starts in.")
        }
    }

    @Test
    fun whatAnActorSendsAsItStartsIsHeardOnTheFramesThread() = playableGameTest {
        val belfry = manager<Belfry>()
        place(Bugler.metadata)
        place(Bellringer.metadata)
        assertEquals(Thread.currentThread().name, belfry.blownOn, "Sent by an added Event.")
        assertEquals(Thread.currentThread().name, belfry.rungOn, "Sent by the started Event of the state an Actor starts in.")
    }

    @Test
    fun whatAnActorSendsAsItStartsIsHeardInTheOrderItWasSent() = playableGameTest {
        place(Bellman.metadata)
        assertEquals(listOf("Rung", "Blown"), manager<Belfry>().heard)
    }

    @Test
    fun aManagersNumberChangedByAddedEventsAndByFramesLosesNoChange() = playableGameTest {
        val cashiers = List(CASHIER_COUNT) { place(Cashier.metadata) }
        cashiers.forEach { it.isOpen = 1f }
        measureAllocatedBytesPerFrame(warmUpFrames = 0, measuredFrames = 2_000)
        cashiers.forEach { it.isOpen = 0f }
        advanceFrames(2)
        val expected = cashiers.sumOf { (it.counted + it.coins).toInt() }
        assertEquals(expected, manager<Till>().count.toInt())
    }

    @Test
    fun aFrameNoActorStartsOnAllocatesNothing() = playableGameTest {
        place(Cashier.metadata)
        assertNoFrameAllocates()
    }

    @Test
    fun oneThatFailsAsItStartsKeepsNoOtherFromStartingAndTriesOnce() = playableGameTest {
        val till = manager<Till>()
        add(unplaced(Klutz.metadata), unplaced(Coin.metadata), unplaced(Klutz.metadata))
        assertFails { advanceFrames() }
        assertEquals(3f, till.count)
        advanceFrames(3)
        assertEquals(3f, till.count)
    }

    @Test
    fun oneRemovingItselfAsItStartsGoesNoFurther() = playableGameTest {
        val mirage = place(Mirage.metadata)
        advanceFrames(3)
        assertEquals(1f, mirage.farewells)
        assertEquals(0f, mirage.arrivals)
        assertEquals(0, actors<Mirage>().size)
    }

    @Test
    fun oneAddingAnotherAsItStartsAddsIt() = playableGameTest {
        place(Tent.metadata)
        assertEquals(1, actors<Banner>().size)
    }

    @Test
    fun oneGoingToASceneAsItStartsGoesThere() = playableGameTest {
        place(Angler.metadata)
        awaitScene(POND)
        assertEquals(2, actors<Mayfly>().size)
        assertEquals(0, actors<Angler>().size)
    }

    @Test
    fun oneAddedAndRemovedBetweenTwoFramesNeverStarts() = playableGameTest {
        val removed = unplaced(Coin.metadata)
        add(removed)
        add(unplaced(Coin.metadata))
        remove(removed)
        advanceFrames(3)
        assertEquals(1f, manager<Till>().count)
    }

    @Test
    fun oneIsntDrawnBeforeItStarted() = playableGameTest {
        val tent = unplaced(Tent.metadata)
        add(tent)
        assertFalse(tent.isVisible)
        advanceFrames()
        assertTrue(tent.isVisible)
    }

    @Test
    fun oneThatComesIntoTheViewAsItStartsIsDrawnOnThatFrame() = playableGameTest {
        advanceFrames()
        val swift = place(Swift.metadata, x = FAR_AWAY)
        assertTrue(swift.isVisible)
        assertContains(manager<ActorManager>().visibleActorsWithinViewport.value, swift)
    }

    @Test
    fun oneThatMovesTheCameraAsItStartsHasWhatWasAddedWithItDrawnOnThatFrame() = playableGameTest {
        advanceFrames()
        val banner = unplaced(Banner.metadata, x = FAR_AWAY)
        placeTogether(unplaced(Beacon.metadata), banner)
        assertContains(manager<ActorManager>().visibleActorsWithinViewport.value, banner)
    }

    @Test
    fun onlyThoseInTheViewAreDrawnOnceASceneIsThere() = playableGameTest {
        goToScene(NEST)
        advanceFrames()
        assertEquals(listOf<Actor>(actor<Swift>()), manager<ActorManager>().visibleActorsWithinViewport.value)
    }

    @Test
    fun whatAnActorSendsAsItStartsWaitsForAPausedGameToGoOn() = playableGameTest {
        val listener = place(Eavesdropper.metadata)
        manager<StateManager>().updateIsRunning(false)
        place(Bugler.metadata)
        advanceFrames(3)
        assertEquals(0f, listener.blows)
        manager<StateManager>().updateIsRunning(true)
        advanceFrames()
        assertEquals(1f, listener.blows)
    }

    @Test
    fun whatAnActorSentWhileTheGameIsPausedIsDroppedOnceItsSceneEnds() = playableGameTest {
        manager<StateManager>().updateIsRunning(false)
        place(Bugler.metadata)
        goToScene(NEST)
        manager<StateManager>().updateIsRunning(true)
        advanceFrames(3)
        assertEquals(emptyList(), manager<Belfry>().heard)
    }

    @Test
    fun aGameWiredByHandWithoutWhatStartsActorsStartsThemOnTheFrameToo() {
        val managers = KubrikoWiring.createManagers().filter { it !is GeneratedStarts }
        managers.filterIsInstance<GeneratedProgress>().single().startWithoutStorage()
        gameTest(EditableMetadata.newSerializationManagerInstance(*GeneratedActorTypes.metadata.toTypedArray()), *managers.toTypedArray()) {
            val first = unplaced(Eavesdropper.metadata)
            val last = unplaced(Eavesdropper.metadata)
            placeTogether(first, unplaced(Bugler.metadata), last)
            assertEquals(listOf(1f, 1f), listOf(first.blows, last.blows))
            assertEquals(Thread.currentThread().name, manager<Belfry>().blownOn)
        }
    }

    /**
     * A class changed by hand before Actors started on the frame sends from Kubriko's thread, beside the frames.
     */
    @Test
    fun whatIsQueuedBesideTheFramesIsAllHeardOnThem() = playableGameTest {
        val listener = place(Eavesdropper.metadata)
        val scenes = manager<GeneratedScenes>()
        val actorManager = manager<ActorManager>()
        val adding = thread { repeat(HECKLER_COUNT) { actorManager.add(Heckler(scenes, scenes.sceneStarted)) } }
        measureAllocatedBytesPerFrame(warmUpFrames = 0, measuredFrames = 2_000)
        adding.join()
        add(Heckler(scenes, scenes.sceneStarted - 1))
        advanceFrames(2)
        assertEquals(HECKLER_COUNT.toFloat(), listener.blows, "All but the one of the last Scene.")
        assertEquals(Thread.currentThread().name, manager<Belfry>().blownOn)
    }

    @Test
    fun aManagerHearingOfAnAddedActorFindsItAmongTheOthers() = playableGameTest {
        val registrar = manager<Registrar>()
        place(Mayfly.metadata)
        assertEquals(1f, registrar.gathered)
        add(Midwife(unplaced(Mayfly.metadata), manager()))
        advanceFrames(3)
        assertEquals(2f, registrar.births)
        assertEquals(3f, registrar.gathered, "The second is among those there as it is heard of.")
    }

    @Test
    fun aSceneThatKotlinEmptiesAtAnyMomentStillGoesOn() = playableGameTest {
        val scenes = manager<GeneratedScenes>()
        repeat(100) { step ->
            val scene = if (step % 2 == 0) POND else NEST
            val clearing = thread {
                val start = System.nanoTime()
                while (System.nanoTime() - start < step * 50_000L) Thread.onSpinWait()
                kubriko.get<ActorManager>().removeAll()
            }
            scenes.goTo(scene)
            measureAllocatedBytesPerFrame(warmUpFrames = 0, measuredFrames = 20)
            clearing.join()
            awaitScene(scene)
            advanceFrames(10)
            assertTrue(scenes.isSceneSettled, "Step $step")
        }
        goToScene(POND)
        assertEquals(2, actors<Mayfly>().size)
    }

    @Test
    fun aHandWrittenParentMayCallWhatItsActorsHearWhileItIsConstructed() = playableGameTest {
        val registrar = manager<Registrar>()
        advanceFrames()
        val hatchling = unplaced(Hatchling.metadata)
        val fledgling = unplaced(Fledgling.metadata)
        hatchling.chirp()
        add(hatchling, fledgling)
        hatchling.chirp()
        assertEquals(List(7) { 0f }, with(hatchling) { listOf(chirps, presses, releases, holds, frames, starts, bumps) }, "It hears nothing before it started.")
        advanceFrames()
        listOf(hatchling::chirp, fledgling::chirp).forEach { it() }
        press(Key.Spacebar)
        advanceFrames()
        release(Key.Spacebar)
        advanceFrames()
        listOf(hatchling, fledgling).forEach {
            assertEquals(listOf(0f, 1f, 1f, 1f, 1f), with(it) { listOf(volume, chirps, presses, releases, starts) })
            assertEquals(2f, it.frames)
            assertTrue(it.bumps > 0f)
        }
        assertEquals(1f, registrar.nestless, "Only before they came.")
        remove(hatchling, fledgling)
        advanceFrames()
        assertEquals(2f to 2f, registrar.fallen to registrar.nestless)
    }

    @Test
    fun oneAddedWhileTheGameIsPausedStartsAndASavedGameKeepsNoneOfIt() = playableGameTest {
        val till = manager<Till>()
        goToScene(BANK)
        manager<StateManager>().updateIsRunning(false)
        add(unplaced(Coin.metadata))
        manager<GeneratedProgress>().save()
        advanceFrames()
        assertEquals(2f, till.count)
        manager<StateManager>().updateIsRunning(true)
        advanceFrames(3)
        val changes = manager<GeneratedScenes>().sceneChanges
        manager<GeneratedProgress>().load()
        advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { manager<GeneratedScenes>().run { sceneChanges > changes && isSceneSettled } }
        assertEquals(1f, till.count, "The Scene's own.")
    }

    @Test
    fun theFirstScenesActorsStartOnTheGamesFirstFrames() = playableGameTest(firstScene = BANK) {
        awaitScene(BANK)
        assertEquals(1f, manager<Till>().count)
    }

    @Test
    fun whatASceneGivesAManagerComesWithAFrameAndBeforeItsActorsStart() = playableGameTest {
        val till = manager<Till>()
        till.count = 5f
        val values = GeneratedActorTypes.Till.metadata.deserializeState("""{"count":0}""").restore()
        add(unplaced(Coin.metadata), values)
        assertEquals(5f, till.count)
        advanceFrames()
        assertEquals(1f, till.count)
        till.interest = 1f
        goToScene(BANK)
        assertEquals(1f, till.count)
    }

    /**
     * A game whose Managers were wired by hand lacks what starts Actors, and even what loads Scenes.
     */
    @Test
    fun aGameWiredByHandStartsEachActorAsItIsAdded() {
        val till = Till()
        gameTest(till) {
            add(unplaced(Coin.metadata), unplaced(Tent.metadata))
            assertEquals(1f, till.count)
            assertEquals(1, actors<Banner>().size)
            assertTrue(actor<Tent>().isVisible)
            advanceFrames(2)
            assertEquals(0, actors<Coin>().size)
        }
    }

    /**
     * Has [scenes] send Blown as Kubriko adds it, as an Actor of [scene].
     */
    private class Heckler(private val scenes: GeneratedScenes, private val scene: Int) : Actor {
        override fun onAdded(kubriko: Kubriko) = scenes.queueBlown(scene, GeneratedScenes.SEND_TO_EVERYONE, null)
    }

    /**
     * Adds [born] in the middle of its first frame, which goes on only once Kubriko lists it.
     */
    private class Midwife(private val born: Actor, private val actorManager: ActorManager) : Actor, Dynamic {
        override val isAlwaysActive = true
        private var isDone = false

        override fun update(deltaTimeInMilliseconds: Int) {
            if (isDone) return
            isDone = true
            actorManager.add(born)
            val giveUp = TimeSource.Monotonic.markNow() + 5.seconds
            while (born !in actorManager.allActors.value && giveUp.hasNotPassedNow()) Thread.onSpinWait()
        }
    }

    private companion object {
        const val HECKLER_COUNT = 1_000
        const val POND = "Pond"
        const val NEST = "Nest"
        const val FAR_AWAY = 50_000f
        const val BANK = "Bank"
        const val CASHIER_COUNT = 20
    }
}
