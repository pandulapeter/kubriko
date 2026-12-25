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

import com.example.playable.generated.GeneratedCast
import com.example.playable.generated.GeneratedProgress
import com.example.playable.generated.GeneratedScenes
import com.example.playable.generated.LocalTraveler
import com.example.playable.generated.Pebble
import com.example.playable.generated.TownGate
import com.example.playable.generated.Traveler
import com.example.playable.generated.TravelerBase
import com.example.playable.generated.Voyage
import com.pandulapeter.kubriko.gameTesting.GameTest
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.ViewportManager
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotSame
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Plays the Actors that stay when the Scene changes (`StayingTypes`).
 */
class StayingTest {

    @Test
    fun oneThatStaysGoesOnWithWhatItWasDoingInTheNextScene() = playableGameTest {
        goToScene(TRAIL)
        val traveler = actor<Traveler>()
        val local = actor<LocalTraveler>()
        traveler.body.position = SceneOffset(40f.sceneUnit, 50f.sceneUnit)
        traveler.order = 1f
        advanceUntil { traveler.naps == 2f }
        val frames = traveler.frames
        goToScene(CHAPEL)
        advanceFrames(2)
        assertSame(traveler, actor<Traveler>(), "The Scene's own is left out.")
        assertEquals(SceneOffset(40f.sceneUnit, 50f.sceneUnit), traveler.body.position)
        assertEquals(1f to TravelerBase.STATE_RESTING, traveler.added to traveler.currentState)
        assertTrue(traveler.frames > frames)
        assertNotSame(local, actor<LocalTraveler>(), "One that doesn't stay is the new Scene's.")
        val naps = traveler.naps
        advanceUntil { traveler.naps == naps + 2f }
        assertNoFrameAllocates()
    }

    @Test
    fun goingBackMakesNoSecondOne() = playableGameTest {
        goToScene(TRAIL)
        val traveler = actor<Traveler>()
        listOf(CHAPEL, TRAIL, CHAPEL).forEach { scene ->
            goToScene(scene)
            advanceFrames(2)
            assertEquals(listOf(traveler), actors<Traveler>(), "In $scene")
        }
        val pebble = actor<Pebble>()
        changeScene { restart() }
        assertNotSame(pebble, actor<Pebble>())
        assertEquals(listOf(traveler), actors<Traveler>(), "Restarted")
        assertEquals(1f, traveler.added)
    }

    @Test
    fun membersOfTheCastStaySideBySideAsThemselves() = playableGameTest {
        goToScene(ABBEY)
        advanceFrames(2)
        val abbot = actor<Traveler>()
        goToScene(PRIORY)
        advanceFrames(2)
        val prior = actors<Traveler>().single { it.castMember == PRIOR }
        assertEquals(setOf(abbot, prior), actors<Traveler>().toSet(), "The traveler who is nobody in particular is left out as well.")
        goToScene(ABBEY)
        advanceFrames(2)
        changeScene { restart() }
        assertEquals(setOf(abbot, prior), actors<Traveler>().toSet())
        assertEquals(listOf(listOf(abbot), listOf(prior)), listOf(ABBOT, PRIOR).map(manager<GeneratedCast>()::actorsOf))
        assertEquals(1f to 1f, abbot.added to prior.added)
    }

    @Test
    fun oneWhoIsNobodyInParticularKeepsAMemberOfItsTypeOut() = playableGameTest {
        goToScene(TRAIL)
        val traveler = actor<Traveler>()
        goToScene(ABBEY)
        advanceFrames(2)
        assertEquals(listOf(traveler), actors<Traveler>())
        assertTrue(manager<GeneratedCast>().run { isAway(ABBOT) && !isGone(ABBOT) })
    }

    @Test
    fun aNewGameKeepsNobodyAndALoadedOneTheMembersOfTheCastItWasSavedWith() = playableGameTest {
        goToScene(ABBEY)
        advanceFrames(2)
        val abbot = actor<Traveler>()
        abbot.order = 7f
        goToScene(SHRINE)
        advanceFrames(2)
        assertSame(abbot, actor<Traveler>())
        val progress = manager<GeneratedProgress>()
        progress.save()
        advanceFrames(2)
        changeScene { progress.startNewGame(SHRINE) }
        assertEquals(emptyList(), actors<Traveler>())
        changeScene { progress.load() }
        val loaded = actor<Traveler>()
        assertNotSame(abbot, loaded)
        assertEquals(ABBOT to 7f, loaded.castMember to loaded.order, "No Scene places the abbot there.")
        assertEquals(0f, manager<TownGate>().departures)
    }

    /**
     * The game is saved while the Scene is still being read, or its Actors are on their way.
     */
    @Test
    fun aGameSavedOnTheWayToTheNextSceneKeepsWhoGoesOnToIt() = playableGameTest {
        goToScene(ABBEY)
        advanceFrames(2)
        val abbot = leaving()
        manager<GeneratedScenes>().goTo(HARBOR)
        manager<GeneratedProgress>().save()
        advanceFrames()
        assertLoadedWith(abbot)
    }

    @Test
    fun aBeatEndingInAnotherSceneSavesWhoGoesOnToIt() = playableGameTest {
        goToScene(ABBEY)
        advanceFrames(2)
        val abbot = leaving()
        manager<Voyage>().sails = 1f
        advanceUntil { manager<Voyage>().storyline.isAt(Voyage.Beats.Aboard) }
        assertTrue(manager<GeneratedProgress>().isThere)
        assertLoadedWith(abbot)
    }

    private fun GameTest.leaving() = actor<Traveler>().apply {
        order = 7f
        body.position = SceneOffset(40f.sceneUnit, 50f.sceneUnit)
    }

    private fun GameTest.assertLoadedWith(abbot: Traveler) {
        awaitScene(HARBOR)
        advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { manager<GeneratedScenes>().isSceneSettled }
        abbot.order = 8f
        changeScene { manager<GeneratedProgress>().load() }
        val loaded = actor<Traveler>()
        assertNotSame(abbot, loaded)
        assertEquals(HARBOR, manager<GeneratedScenes>().shownScene)
        assertEquals(Triple(ABBOT, 7f, SceneOffset(40f.sceneUnit, 50f.sceneUnit)), Triple(loaded.castMember, loaded.order, loaded.body.position))
    }

    @Test
    fun itIsCountedInEverySceneAndNobodyIsToldItLeft() = playableGameTest {
        val gate = manager<TownGate>()
        goToScene(TRAIL)
        advanceFrames(2)
        assertEquals(2f, gate.arrivals)
        repeat(5) {
            goToScene(CHAPEL)
            advanceFrames(3)
            goToScene(TRAIL)
            advanceFrames(3)
        }
        assertEquals(0f to 0f, gate.departures to gate.empty)
        // The traveler and the local one, and a new local one with each change.
        assertEquals(2f + 10f, gate.arrivals)
    }

    @Test
    fun theCameraGoesOnFollowingIt() = playableGameTest {
        goToScene(TRAIL)
        val traveler = actor<Traveler>()
        traveler.order = 2f
        advanceFrames(2)
        goToScene(CHAPEL)
        traveler.body.position = SceneOffset(500f.sceneUnit, 20f.sceneUnit)
        advanceFrames(2)
        assertEquals(traveler.body.position, manager<ViewportManager>().cameraPosition.value)
    }

    @Test
    fun oneRemovedIsGoneOnceAndTheNextScenePlacesItsOwn() = playableGameTest {
        val gate = manager<TownGate>()
        goToScene(TRAIL)
        val traveler = actor<Traveler>()
        advanceFrames(2)
        goToScene(CHAPEL)
        advanceFrames(2)
        traveler.order = 4f
        advanceFrames(3)
        assertEquals(1f, gate.departures)
        assertEquals(emptyList(), actors<Traveler>())
        goToScene(TRAIL)
        advanceFrames(2)
        val next = actor<Traveler>()
        assertNotSame(traveler, next)
        assertEquals(100f to 1f, next.body.position.x.raw to next.added)
    }

    /**
     * Its own Blocks go to the Scene, and remove it at any moment of the change.
     */
    @Test
    fun oneRemovedInTheMiddleOfAChangeIsToldOnlyOnce() = playableGameTest {
        val gate = manager<TownGate>()
        repeat(20) { round ->
            goToScene(TRAIL)
            advanceFrames(2)
            val traveler = actor<Traveler>()
            val departures = gate.departures
            val changes = manager<GeneratedScenes>().sceneChanges
            traveler.order = 3f
            advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { manager<GeneratedScenes>().sceneChanges > changes }
            traveler.order = 4f
            awaitScene(CHAPEL)
            advanceFrames(3)
            assertTrue(traveler !in actors<Traveler>(), "Round $round")
            assertTrue(traveler.isRemoved, "Round $round")
            assertTrue(gate.departures - departures <= 1f, "Round $round")
        }
    }

    /**
     * Has [change] start a Scene change, and plays on until its Actors are there.
     */
    private fun GameTest.changeScene(change: GeneratedScenes.() -> Unit) {
        val scenes = manager<GeneratedScenes>()
        val changes = scenes.sceneChanges
        scenes.change()
        advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { scenes.sceneChanges > changes && scenes.isSceneSettled }
        advanceFrames(3)
    }

    private companion object {
        const val TRAIL = "Trail"
        const val CHAPEL = "Chapel"
        const val ABBEY = "Abbey"
        const val PRIORY = "Priory"
        const val SHRINE = "Shrine"
        const val HARBOR = "Harbor"
        const val ABBOT = "Abbot"
        const val PRIOR = "Prior"
    }
}
