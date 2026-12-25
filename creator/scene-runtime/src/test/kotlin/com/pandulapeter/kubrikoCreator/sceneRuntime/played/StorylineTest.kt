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

import com.example.playable.generated.Bard
import com.example.playable.generated.Chronicle
import com.example.playable.generated.Fable
import com.example.playable.generated.KubrikoWiring
import com.example.playable.generated.Skald
import com.pandulapeter.kubriko.gameTesting.GameTest
import com.pandulapeter.kubriko.logger.Logger
import com.pandulapeter.kubriko.manager.StateManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * Plays the storyline of `StorylineTypes`: how it goes from beat to beat, and what the types learn of it.
 */
class StorylineTest {

    @Test
    fun aStoryGoesOnOnceWhatItsBeatWaitsForIsSo() = playableGameTest {
        val bard = place(Bard.metadata)
        advanceFrames(3)
        assertTrue(chronicle.storyline.isAt(Chronicle.Beats.Opening))
        assertEquals(1f, chronicle.opened)
        assertEquals(listOf("Get ready."), journal())
        assertEquals(listOf(0f, 0f, 0f), listOf(bard.isListening, bard.hasListened, bard.isPast))
        chronicle.ready = 1f
        advanceFrames(3)
        assertTrue(chronicle.storyline.isAt(Chronicle.Beats.Listening))
        assertEquals(listOf(1f, 1f, 0f), listOf(bard.isListening, bard.hasListened, bard.isPast))
        assertEquals(1f, chronicle.opened, "A beat's Blocks run once.")
        send(bard)
        assertTrue(chronicle.storyline.isAt(Chronicle.Beats.Crossroads), "One without Blocks is over at once.")
        assertTrue(chronicle.storyline.hasFinished(Chronicle.Beats.Passing))
        assertEquals(listOf(0f, 1f, 1f), listOf(bard.isListening, bard.hasListened, bard.isPast))
        chronicle.path = 2f
        advanceFrames(3)
        assertTrue(chronicle.storyline.isAt(Chronicle.Beats.Closing))
        assertEquals(0f, chronicle.detours, "It went past that one.")
        assertFalse(chronicle.storyline.hasReached(Chronicle.Beats.Detour))
        advanceBy(milliseconds = 700)
        assertTrue(chronicle.storyline.isOver)
        assertEquals(1f, chronicle.closed)
        assertTrue(chronicle.storyline.hasFinished(Chronicle.Beats.Closing))
        assertEquals(listOf("Get ready.", "Heard so far: 0", "It is told."), journal())
        advanceBy(milliseconds = 700)
        assertEquals(1f to 1f, chronicle.opened to chronicle.closed, "A story that is over stays so.")
    }

    @Test
    fun whereTheStoryIsIsToldAndLoggedWhileCreatorPlaysTheGame() {
        KubrikoWiring.isLoggingEnabled = true
        Logger.clearLogs()
        try {
            playableGameTest {
                assertEquals("", KubrikoWiring.describeGame(kubriko)?.get("beat/Chronicle"), "It starts on the first frame.")
                advanceFrames(3)
                chronicle.path = 3f
                assertEquals(
                    mapOf("beat/Chronicle" to "Opening", "fact/Chronicle/opened" to "1", "fact/Chronicle/path" to "3"),
                    KubrikoWiring.describeGame(kubriko)?.filterKeys { it in setOf("beat/Chronicle", "fact/Chronicle/opened", "fact/Chronicle/path") },
                )
                chronicle.ready = 1f
                advanceFrames(3)
                send(place(Bard.metadata))
                advanceFrames(3)
                assertEquals("-", KubrikoWiring.describeGame(kubriko)?.get("beat/Chronicle"))
                assertEquals(
                    listOf("The story is at the beat Opening.", "The story is at the beat Listening.", "The story is at the beat Passing.", "The story is at the beat Crossroads.", "The story is over."),
                    Logger.logs.value.filter { it.source == "Chronicle" }.map { it.message }.asReversed(),
                )
            }
        } finally {
            KubrikoWiring.isLoggingEnabled = false
        }
    }

    @Test
    fun aStoryGoesBackToABeatAndWaitsForItsEventAgain() = playableGameTest {
        val bard = place(Bard.metadata)
        toCrossroads(bard)
        chronicle.path = 1f
        advanceFrames(4)
        assertTrue(chronicle.storyline.isAt(Chronicle.Beats.Listening), "What it heard the first time isn't news.")
        assertEquals(listOf("Get ready.", "Heard so far: 1"), journal())
        assertTrue(chronicle.storyline.hasFinished(Chronicle.Beats.Listening), "It was past it once.")
        send(bard)
        assertTrue(chronicle.storyline.isAt(Chronicle.Beats.Crossroads))
        assertEquals(2f, chronicle.heard)
    }

    @Test
    fun aStoryEndsWhereItsBlocksSay() = playableGameTest {
        toCrossroads(place(Bard.metadata))
        chronicle.path = 3f
        advanceFrames(3)
        assertTrue(chronicle.storyline.isOver)
        assertEquals(0f to 0f, chronicle.detours to chronicle.closed)
        assertNoFrameAllocates()
    }

    @Test
    fun aRoutineWaitsForTheNextTimeAnEventComes() = playableGameTest {
        val bard = place(Bard.metadata)
        send(bard)
        bard.order = 2f
        advanceFrames(5)
        assertEquals(0f, bard.waited, "It came before the routine waited.")
        assertNoFrameAllocates()
        send(bard)
        assertEquals(1f, bard.waited)
    }

    @Test
    fun aRoutineAnActorInheritsHearsWhatItsOwnEventReceives() = playableGameTest {
        val skald = place(Skald.metadata)
        skald.order = 2f
        advanceFrames(5)
        assertEquals(0f to 0f, skald.heard to skald.waited)
        skald.order = 1f
        advanceFrames(4)
        assertEquals(1f to 1f, skald.heard to skald.waited)
    }

    @Test
    fun aStoryStartsAtTheBeatTheGameIsPlayedFrom() {
        KubrikoWiring.firstBeatOverride = "Crossroads"
        try {
            playableGameTest {
                advanceFrames(3)
                assertTrue(chronicle.storyline.isAt(Chronicle.Beats.Crossroads))
                assertTrue(chronicle.storyline.hasFinished(Chronicle.Beats.Listening))
                assertEquals(1f, chronicle.ready, "It is as the first beat waits for it to be.")
                assertEquals(0f, chronicle.opened, "Its Blocks didn't run.")
                assertEquals(listOf("Get ready.", "Heard so far: 0"), journal())
                chronicle.path = 3f
                advanceFrames(3)
                assertTrue(chronicle.storyline.isOver)
            }
        } finally {
            KubrikoWiring.firstBeatOverride = null
        }
    }

    @Test
    fun theFirstScenesValuesDontReplaceTheFactsOfTheBeatTheGameIsPlayedFrom() {
        playableGameTest(firstScene = "Tavern") {
            awaitScene("Tavern")
            advanceFrames(2)
            assertEquals(7f, chronicle.heard)
        }
        KubrikoWiring.firstBeatOverride = "Crossroads"
        try {
            playableGameTest(firstScene = "Tavern") {
                awaitScene("Tavern")
                advanceFrames(2)
                assertEquals(0f, chronicle.heard)
                assertEquals(4f, manager<Fable>().told, "It is played from no beat of this one.")
                goToScene("Arena")
                goToScene("Tavern")
                advanceFrames(2)
                assertEquals(7f, chronicle.heard, "A Scene gone to later gives its values.")
            }
        } finally {
            KubrikoWiring.firstBeatOverride = null
        }
    }

    @Test
    fun aBeatIsPlayedFromInTheSceneItIsTriedOutIn() {
        KubrikoWiring.firstSceneOverride = "Tavern"
        KubrikoWiring.firstBeatOverride = "Crossroads"
        try {
            playableGameTest(firstScene = "Arena") {
                awaitScene("Tavern")
                advanceFrames(2)
                assertTrue(chronicle.storyline.isAt(Chronicle.Beats.Crossroads))
            }
        } finally {
            KubrikoWiring.firstSceneOverride = null
            KubrikoWiring.firstBeatOverride = null
        }
    }

    @Test
    fun aPausedStoryWaits() = playableGameTest {
        advanceFrames(2)
        manager<StateManager>().updateIsRunning(false)
        advanceFrames(2)
        chronicle.ready = 1f
        advanceBy(milliseconds = 300)
        assertTrue(chronicle.storyline.isAt(Chronicle.Beats.Opening))
        manager<StateManager>().updateIsRunning(true)
        advanceFrames(4)
        assertTrue(chronicle.storyline.isAt(Chronicle.Beats.Listening))
    }

    private val GameTest.chronicle get() = manager<Chronicle>()

    private fun GameTest.journal() = chronicle.storyline.journal.map { it.text }

    private fun GameTest.send(bard: Bard) {
        bard.order = 1f
        advanceFrames(5)
    }

    private fun GameTest.toCrossroads(bard: Bard) {
        chronicle.ready = 1f
        advanceFrames(4)
        send(bard)
        assertTrue(chronicle.storyline.isAt(Chronicle.Beats.Crossroads))
    }
}
