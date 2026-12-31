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

import com.example.playable.generated.Conductor
import com.example.playable.generated.Dancer
import com.example.playable.generated.Juggler
import com.example.playable.generated.Lodger
import com.example.playable.generated.Napper
import com.example.playable.generated.Prodigy
import com.example.playable.generated.Pupil
import com.example.playable.generated.Sleeper
import com.example.playable.generated.Snoozer
import com.example.playable.generated.Tinkerer
import com.example.playable.generated.Truant
import com.example.playable.generated.Waiter
import com.example.playable.generated.Winder
import com.example.playable.words.Clockwork
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Plays the types of `TakingTimeTypes`: when the routines of states and named ones start and end, what the Blocks that
 * wait in them wait for, custom Blocks and hand-written functions that take time, local values kept across frames, and
 * what a Kotlin Block's `break`, `continue`, and `return` leave.
 */
class TakingTimeTest {

    @Test
    fun aStatesRoutineStartsWithItsStateAndGoesOnOnTheFrameItsWaitIsOver() = playableGameTest {
        val sleeper = place(Sleeper.metadata)
        advanceFrames()
        assertEquals(1f, sleeper.mornings, "The first state's starts as the Actor is added.")
        assertEquals(0f, sleeper.dozes)
        sleeper.order = 1f
        advanceFrames()
        assertEquals(1f, sleeper.dozes, "An every-frame Event switched, so it starts on that frame.")
        advanceFrames(WAIT_FRAMES - 1)
        assertEquals(0f, sleeper.dreams, "After 96 ms of the 100.")
        advanceFrames()
        assertEquals(1f, sleeper.dreams, "After 112 ms.")
        advanceFrames(WAIT_FRAMES - 2)
        assertEquals(0f, sleeper.rests, "After 192 ms of the 200.")
        advanceFrames()
        assertEquals(1f, sleeper.rests, "After 208 ms: the second wait is as much shorter as the first was longer.")
        assertEquals(Sleeper.STATE_AWAKE, sleeper.currentState)
        assertEquals(1f, sleeper.stirs, "The Blocks up to the next one that takes time still run.")
        assertEquals(1f, sleeper.mornings, "A state switched to in a routine starts its own on the next frame.")
        advanceFrames()
        assertEquals(2f, sleeper.mornings)
        assertNoFrameAllocates()
        assertEquals(0f, sleeper.oversleeps)
        assertEquals(1f, sleeper.dozes)
        assertEquals(2f, sleeper.mornings, "One that ended doesn't run again.")
    }

    @Test
    fun aStatesRoutineEndsWithItsStateAndStartsFromItsFirstBlockAgain() = playableGameTest {
        val sleeper = place(Sleeper.metadata)
        sleeper.order = 1f
        advanceFrames(1 + WAIT_FRAMES)
        assertEquals(1f, sleeper.dreams)
        sleeper.order = 2f
        advanceFrames(3 * WAIT_FRAMES)
        assertEquals(0f, sleeper.rests)
        sleeper.order = 1f
        advanceFrames()
        assertEquals(2f, sleeper.dozes)
        advanceFrames(WAIT_FRAMES - 1)
        assertEquals(1f, sleeper.dreams, "The wait is a whole one again.")
        advanceFrames()
        assertEquals(2f, sleeper.dreams)
        assertNoFrameAllocates()
        assertEquals(1f, sleeper.rests)
    }

    @Test
    fun aRoutineStartedByAnotherBeginsOnTheNextFrameWhateverTheirNames() = playableGameTest {
        val juggler = place(Juggler.metadata)
        juggler.order = START_MIDDLE
        advanceFrames()
        assertEquals(1f, juggler.middleAt, "An every-frame Event started it, so it begins on that frame.")
        assertEquals(0f, juggler.alphaAt)
        assertEquals(0f, juggler.zuluAt)
        advanceFrames()
        assertEquals(2f, juggler.alphaAt)
        assertEquals(2f, juggler.zuluAt)
        assertNoFrameAllocates()
        assertEquals(1f, juggler.middleAt)
        assertEquals(1f, juggler.middleEnds)
        assertEquals(2f, juggler.alphaAt)
        assertEquals(2f, juggler.zuluAt)
    }

    @Test
    fun startingARunningRoutineStartsItOverOnlyWhenAskedTo() = playableGameTest {
        val juggler = place(Juggler.metadata)
        juggler.order = START_MIDDLE
        advanceFrames(4)
        juggler.order = START_MIDDLE
        advanceFrames(WAIT_FRAMES - 3)
        assertEquals(1f, juggler.middleAt)
        assertEquals(1f, juggler.middleEnds, "It went on where it was.")
        juggler.order = START_MIDDLE
        advanceFrames(4)
        assertEquals(9f, juggler.middleAt, "One that ended starts again.")
        juggler.order = RESTART_MIDDLE
        advanceFrames()
        assertEquals(13f, juggler.middleAt)
        advanceFrames(WAIT_FRAMES - 1)
        assertEquals(1f, juggler.middleEnds)
        advanceFrames()
        assertEquals(2f, juggler.middleEnds)
        assertNoFrameAllocates()
    }

    @Test
    fun aStoppedRoutineRunsNoneOfTheBlocksAfterItsWait() = playableGameTest {
        val juggler = place(Juggler.metadata)
        juggler.order = START_MIDDLE
        advanceFrames(2)
        juggler.order = STOP_MIDDLE
        advanceFrames()
        assertNoFrameAllocates()
        assertEquals(0f, juggler.middleEnds)
    }

    @Test
    fun aRoutineStoppingItselfRunsTheBlocksUpToTheNextThatTakesTime() = playableGameTest {
        val juggler = place(Juggler.metadata)
        juggler.order = START_QUITTING
        advanceFrames()
        assertEquals(1f, juggler.quits)
        assertNoFrameAllocates()
        assertEquals(1f, juggler.quits)
        assertEquals(0f, juggler.lingers)
    }

    @Test
    fun aRoutinesLocalValuesLastWhileItRunsAndStartOverWithIt() = playableGameTest {
        val juggler = place(Juggler.metadata)
        juggler.order = START_COUNTING
        advanceFrames()
        assertEquals(11f, juggler.counted)
        advanceFrames(2 * SHORT_WAIT_FRAMES)
        assertEquals(13f, juggler.counted)
        juggler.order = STOP_COUNTING
        advanceFrames(2 * SHORT_WAIT_FRAMES)
        assertEquals(13f, juggler.counted)
        juggler.order = START_COUNTING
        advanceFrames()
        assertEquals(11f, juggler.counted)
        assertNoFrameAllocates()
    }

    @Test
    fun waitUntilGoesOnOnTheFrameItsConditionIsTrue() = playableGameTest {
        val waiter = place(Waiter.metadata)
        advanceFrames(20)
        assertEquals(0f, waiter.openings)
        waiter.door = 1f
        advanceFrames()
        assertEquals(1f, waiter.openings)
        val another = place(Waiter.metadata)
        another.door = 1f
        advanceFrames()
        assertEquals(1f, another.openings, "One already true keeps the routine for no frame.")
        assertNoFrameAllocates()
        assertEquals(1f, waiter.openings)
    }

    @Test
    fun sectionsThatWaitRunTheirRoundsAndTheirElse() = playableGameTest {
        val waiter = place(Waiter.metadata)
        waiter.door = 1f
        advanceFrames()
        assertEquals(0f, waiter.servings)
        advanceFrames(SHORT_WAIT_FRAMES)
        assertEquals(1f, waiter.servings)
        advanceFrames(SHORT_WAIT_FRAMES)
        assertEquals(2f, waiter.servings)
        assertEquals(0f, waiter.hurries)
        waiter.patience = 0.048f
        advanceFrames(SHORT_WAIT_FRAMES)
        assertEquals(3f, waiter.servings)
        assertEquals(0f, waiter.rounds)
        advanceFrames(2)
        assertEquals(0f, waiter.lingers)
        advanceFrames()
        assertEquals(1f, waiter.lingers)
        assertEquals(0f, waiter.hurries)
        assertNoFrameAllocates()
        assertEquals(3f, waiter.servings)
    }

    @Test
    fun repeatForeverWithNothingThatWaitsGoesRoundOnceAFrame() = playableGameTest {
        val waiter = place(Waiter.metadata)
        waiter.door = 1f
        advanceFrames(1 + 3 * SHORT_WAIT_FRAMES)
        assertEquals(1f, waiter.hurries)
        assertEquals(1f, waiter.rounds, "It begins on the frame the Blocks before it are done.")
        advanceFrames(10)
        assertEquals(11f, waiter.rounds)
        assertNoFrameAllocates()
        assertEquals(1f, waiter.hurries)
    }

    @Test
    fun aRoutineWaitsForACustomBlockThatTakesTime() = playableGameTest {
        val dancer = place(Dancer.metadata)
        dancer.order = SOLO
        advanceFrames()
        assertEquals(1f, dancer.twirls)
        advanceFrames(WAIT_FRAMES - 1)
        assertEquals(0f, dancer.solos)
        advanceFrames()
        assertEquals(1f, dancer.solos)
        assertEquals(6f, dancer.lastPace, "What it changed of its parameter is kept across its wait.")
        assertEquals(2f, dancer.lastTurns)
        dancer.order = SOLO
        advanceFrames(1 + WAIT_FRAMES)
        assertEquals(2f, dancer.solos)
        assertEquals(6f, dancer.lastPace)
        assertEquals(2f, dancer.lastTurns, "Its local value started over with it.")
        assertNoFrameAllocates()
        assertEquals(2f, dancer.twirls)
    }

    @Test
    fun aCallStartsACustomBlockThatRunsOverForBothItsCallers() = playableGameTest {
        val dancer = place(Dancer.metadata)
        dancer.order = SOLO
        advanceFrames(4)
        dancer.order = DUET
        advanceFrames()
        assertEquals(2f, dancer.twirls)
        advanceFrames(WAIT_FRAMES - 1)
        assertEquals(0f, dancer.solos)
        assertEquals(0f, dancer.duets, "Two callers don't make it run twice a frame.")
        advanceFrames()
        assertEquals(1f, dancer.solos)
        assertEquals(1f, dancer.duets)
        assertEquals(8f, dancer.lastPace)
        assertEquals(2f, dancer.lastTurns)
        assertNoFrameAllocates()
        assertEquals(2f, dancer.twirls)
    }

    @Test
    fun aCallerGoesOnOnceTheCustomBlockEndsThoughAnotherCallsItAgainAtOnce() = playableGameTest {
        val dancer = place(Dancer.metadata)
        dancer.order = ENCORE
        advanceFrames()
        dancer.order = SOLO
        advanceFrames()
        dancer.order = DUET
        advanceFrames(1 + WAIT_FRAMES)
        assertEquals(1f, dancer.encores)
        assertEquals(1f, dancer.solos, "It runs after the routine calling it again.")
        assertEquals(1f, dancer.duets, "It runs before that.")
        assertNoFrameAllocates()
        assertEquals(1f, dancer.solos)
        assertEquals(1f, dancer.duets)
    }

    @Test
    fun aHandWrittenFunctionsStepIsCalledFromTheFrameAfterItsCall() = playableGameTest {
        val clockwork = manager<Clockwork>()
        val winder = place(Winder.metadata)
        winder.turns = 3f
        winder.order = 1f
        advanceFrames()
        assertEquals(1, clockwork.windings)
        assertEquals(0, clockwork.steps)
        advanceFrames(2)
        assertEquals(2, clockwork.steps)
        assertEquals(0f, winder.finishes)
        advanceFrames()
        assertEquals(3, clockwork.steps)
        assertEquals(1f, winder.finishes, "It goes on on the frame the step says it is done.")
        winder.turns = 0f
        winder.order = 1f
        advanceFrames()
        assertEquals(1f, winder.finishes)
        advanceFrames()
        assertEquals(2f, winder.finishes)
        assertNoFrameAllocates()
        assertEquals(2, clockwork.windings)
        assertEquals(4, clockwork.steps)
    }

    @Test
    fun aKotlinBlocksBreakAndContinueSkipTheBlocksUpToTheNextThatTakesTime() = playableGameTest {
        listOf(BREAK, CONTINUE).forEach { mode ->
            val tinkerer = place(Tinkerer.metadata)
            tinkerer.mode = mode
            advanceFrames()
            assertEquals(1f, tinkerer.tries)
            advanceFrames(SHORT_WAIT_FRAMES)
            assertEquals(1f, tinkerer.waits, "The Block that waits still ran.")
            assertEquals(2f, tinkerer.tries)
            assertEquals(0f, tinkerer.successes)
        }
        assertNoFrameAllocates()
    }

    @Test
    fun aKotlinBlocksReturnRunsTheBlocksSinceTheLastWaitAgainOnTheNextFrame() = playableGameTest {
        val tinkerer = place(Tinkerer.metadata)
        tinkerer.mode = RETURN
        advanceFrames(5)
        assertEquals(5f, tinkerer.tries)
        assertEquals(0f, tinkerer.successes)
        assertEquals(0f, tinkerer.waits)
        tinkerer.mode = 0f
        advanceFrames()
        assertEquals(1f, tinkerer.successes)
        advanceFrames(SHORT_WAIT_FRAMES)
        assertEquals(1f, tinkerer.waits)
        assertEquals(2f, tinkerer.successes)
        assertNoFrameAllocates()
    }

    @Test
    fun aChildsRoutinesAndCustomBlocksThatTakeTimeReplaceItsParents() = playableGameTest {
        val pupil = place(Pupil.metadata)
        val prodigy = place(Prodigy.metadata)
        val truant = place(Truant.metadata)
        listOf(pupil, prodigy, truant).forEach { it.order = 1f }
        advanceFrames(1 + SHORT_WAIT_FRAMES)
        assertEquals(1f, pupil.breaks)
        assertEquals(10f, prodigy.breaks)
        assertEquals(1f, truant.breaks)
        assertEquals(0f, pupil.lessons)
        assertEquals(1f, prodigy.lessons)
        assertEquals(10f, prodigy.pages)
        advanceFrames(WAIT_FRAMES - SHORT_WAIT_FRAMES)
        assertEquals(1f, pupil.lessons)
        assertEquals(1f, pupil.pages)
        assertEquals(1f, truant.skips)
        assertNoFrameAllocates()
        assertEquals(0f, truant.lessons)
        assertEquals(0f, truant.pages)
    }

    @Test
    fun aManagerTypesRoutineWaitsForItsOwnCustomBlock() = playableGameTest {
        val conductor = manager<Conductor>()
        conductor.order = 1f
        advanceFrames(WAIT_FRAMES)
        assertEquals(0f, conductor.beats)
        advanceFrames()
        assertEquals(1f, conductor.beats)
        assertEquals(1f, conductor.performances)
        assertNoFrameAllocates()
        assertEquals(1f, conductor.performances)
    }

    @Test
    fun everyActorTypeWaitsForTheSharedCustomBlocksThatTakeTime() = playableGameTest {
        val napper = unplaced(Napper.metadata)
        val snoozer = unplaced(Snoozer.metadata)
        val lodger = unplaced(Lodger.metadata)
        placeTogether(napper, snoozer, lodger)
        advanceFrames(SHORT_WAIT_FRAMES)
        assertEquals(0f to 0f, snoozer.snoozes to lodger.unpacks)
        advanceFrames()
        assertEquals(1f to 0f, snoozer.snoozes to snoozer.wakes)
        assertEquals(1f to 1f, lodger.unpacks to lodger.stays)
        advanceFrames(WAIT_FRAMES - 2)
        assertEquals(0f, napper.wakes, "The second one it waits for isn't over.")
        advanceFrames(2)
        assertEquals(1f, napper.wakes)
        assertNoFrameAllocates()
        assertEquals(1f, napper.wakes)
    }

    private companion object {

        /**
         * How many frames after the one it starts on a wait of `TakingTimeTypes.WAIT_SECONDS` ends.
         */
        const val WAIT_FRAMES = 7

        /**
         * How many a wait of `TakingTimeTypes.SHORT_WAIT_SECONDS` takes.
         */
        const val SHORT_WAIT_FRAMES = 2
        const val START_MIDDLE = 1f
        const val RESTART_MIDDLE = 2f
        const val STOP_MIDDLE = 3f
        const val START_QUITTING = 4f
        const val START_COUNTING = 5f
        const val STOP_COUNTING = 6f
        const val SOLO = 1f
        const val DUET = 2f
        const val ENCORE = 3f
        const val BREAK = 1f
        const val CONTINUE = 2f
        const val RETURN = 3f
    }
}
