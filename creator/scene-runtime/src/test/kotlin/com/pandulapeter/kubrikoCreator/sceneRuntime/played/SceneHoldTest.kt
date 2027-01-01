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
import com.example.playable.generated.Circus
import com.example.playable.generated.Dreamer
import com.example.playable.generated.Fledgling
import com.example.playable.generated.GeneratedProgress
import com.example.playable.generated.GeneratedScenes
import com.example.playable.generated.Hatchling
import com.example.playable.generated.HatchlingBase
import com.example.playable.generated.Lantern
import com.example.playable.generated.Lemming
import com.example.playable.generated.Marble
import com.example.playable.generated.Otter
import com.example.playable.generated.Patron
import com.example.playable.generated.Swallow
import com.example.playable.generated.Visitor
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.gamepadInput.GamepadButton
import com.pandulapeter.kubriko.manager.StateManager
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * Plays the odd moments of what `SceneEndTest` does: what else runs on every frame of the Actors that leave, and frames, failures, and
 * Scenes that come at a bad time.
 */
class SceneHoldTest {

    @Test
    fun aHandWrittenParentHearsNoKeysHeldUntilTheActorsGoOn() = heldGameTest { reading ->
        goToScene(CLIFF)
        val otter = place(Otter.metadata)
        press(Key.Spacebar)
        advanceFrames()
        assertNotEquals(0, otter.strokes())
        reading.isWaiting = true
        manager<GeneratedScenes>().goTo(VALLEY)
        advanceFrames()
        val strokes = otter.strokes()
        advanceFrames(FRAMES_HELD)
        assertEquals(strokes, otter.strokes())
        reading.isBroken = true
        reading.isWaiting = false
        goOnTogether(actors<Lemming>().first(), actors<Lemming>().last())
        assertTrue(otter.strokes() > strokes)
    }

    @Test
    fun whatIsOfferedStaysAsItWasUntilTheActorsGoOn() = heldGameTest { reading ->
        goToScene(CLIFF)
        val booth = place(Booth.metadata)
        val visitor = place(Visitor.metadata)
        advanceFrames(2)
        reading.isWaiting = true
        manager<GeneratedScenes>().goTo(VALLEY)
        advanceFrames(2)
        booth.open = 0f
        assertTrue(booth._offer(visitor), "It isn't asked again.")
        reading.isBroken = true
        reading.isWaiting = false
        goOnTogether(actors<Lemming>().first(), actors<Lemming>().last())
        assertFalse(booth._offer(visitor))
        assertEquals(listOf(1f, 1f), listOf(booth.arrivals, booth.departures))
    }

    @Test
    fun aFamilyConstructedMeanwhileStartsAndGoesOnWithTheOthers() = heldGameTest { reading ->
        goToScene(CLIFF)
        press(Key.Spacebar)
        reading.isWaiting = true
        manager<GeneratedScenes>().goTo(VALLEY)
        advanceFrames()
        val family = listOf<HatchlingBase>(unplaced(Hatchling.metadata), unplaced(Fledgling.metadata))
        add(*family.toTypedArray())
        advanceFrames(FRAMES_HELD)
        family.forEach { it.chirp() }
        fun heard() = family.map { listOf(it.starts, it.chirps, it.presses, it.releases, it.frames, it.holds, it.bumps) }
        assertEquals(List(2) { listOf(1f, 1f, 0f, 0f, 0f, 0f, 0f) }, heard())
        reading.isBroken = true
        reading.isWaiting = false
        goOnTogether(actors<Lemming>().first(), actors<Lemming>().last())
        family.forEach { assertTrue(it.frames > 0f && it.holds > 0f && it.bumps > 0f) }
    }

    @Test
    fun oneThatStaysNeverGoesThroughWhatItTouches() = heldGameTest { reading ->
        val scenes = manager<GeneratedScenes>()
        goToScene(CLIFF)
        val marble = place(Marble.metadata, y = MARBLE_Y)
        val lantern = place(Lantern.metadata)
        awaitCollisions()
        fun assertInPlace() = assertEquals(marblePlaces[marble.frames.toInt()], marble.body.position, "After ${marble.frames} frames.")
        repeat(12) { round ->
            // Some of these rounds end in a wall, and all on the turf.
            repeat(7 * round) {
                advanceFrames()
                assertInPlace()
            }
            val isFailing = round % 3 == 0
            val sceneChanges = scenes.sceneChanges
            reading.isWaiting = true
            if (isFailing) scenes.goTo(VALLEY) else scenes.restart()
            val (frames, lanternFrames) = marble.frames to lantern.frames
            advanceFrames(100)
            assertEquals(frames to lanternFrames + 100f, marble.frames to lantern.frames)
            reading.isBroken = isFailing
            reading.isWaiting = false
            if (isFailing) advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { marble.frames > frames } else awaitChange(sceneChanges)
            assertInPlace()
            awaitCollisions()
        }
        assertTrue(marble.frames > 400f)
    }

    @Test
    fun oneThatStandsStillThoughItStaysHearsNoPress() = heldGameTest { reading ->
        goToScene(CLIFF)
        val marble = place(Marble.metadata, y = MARBLE_Y)
        press(Key.Spacebar)
        reading.isWaiting = true
        manager<GeneratedScenes>().goTo(VALLEY)
        advanceFrames()
        release(Key.Spacebar)
        press(Key.Spacebar)
        release(Key.Spacebar)
        advanceFrames()
        assertEquals(1f to 1f, marble.presses to marble.releases, "Only what it heard pressed before is released.")
        reading.isWaiting = false
        awaitScene(VALLEY)
        advanceFrames(3)
        press(Key.Spacebar)
        advanceFrames()
        assertEquals(2f, marble.presses)
    }

    @Test
    fun oneThatStandsStillThoughItStaysInteractsWithNobody() = heldGameTest { reading ->
        goToScene(CLIFF)
        val booth = place(Booth.metadata)
        val patron = place(Patron.metadata)
        gamepad()
        advanceFrames(2)
        assertEquals("Buy", patron.offer)
        fun pressBoth() {
            press(GamepadButton.SOUTH)
            advanceFrames()
            release(GamepadButton.SOUTH)
            press(Key.E)
            advanceFrames()
            release(Key.E)
            advanceFrames()
        }
        reading.isWaiting = true
        manager<GeneratedScenes>().goTo(VALLEY)
        advanceFrames()
        pressBoth()
        assertEquals(0f, booth.uses)
        reading.isBroken = true
        reading.isWaiting = false
        goOnTogether(actors<Lemming>().first(), actors<Lemming>().last())
        pressBoth()
        assertEquals(2f, booth.uses)
    }

    @Test
    fun aPauseIsNoneOfTheTenSeconds() = heldGameTest { reading ->
        val scenes = manager<GeneratedScenes>()
        val state = manager<StateManager>()
        goToScene(CLIFF)
        val lemming = actors<Lemming>().first()
        reading.isWaiting = true
        scenes.goTo(VALLEY)
        advanceFrames(2)
        state.updateIsRunning(false)
        repeat(120) {
            scenes.moveLastHeldFrameBack(by = 1_000_000_000L)
            advanceFrames()
        }
        state.updateIsRunning(true)
        val frames = lemming.frames
        advanceFrames(FRAMES_HELD)
        assertEquals(frames, lemming.frames)
        reading.isWaiting = false
        awaitScene(VALLEY)
    }

    @Test
    fun thoseThatSleepStandStillToo() = heldGameTest { reading ->
        goToScene(CLIFF)
        val dreamer = place(Dreamer.metadata, x = FAR_AWAY)
        advanceFrames(10)
        val frames = dreamer.frames
        reading.isWaiting = true
        manager<GeneratedScenes>().goTo(VALLEY)
        advanceFrames()
        // It comes to the middle as it starts.
        val swallow = place(Swallow.metadata, x = FAR_AWAY)
        advanceFrames(FRAMES_HELD)
        assertEquals(listOf(0f, frames), listOf(swallow.frames, dreamer.frames))
        reading.isBroken = true
        reading.isWaiting = false
        goOnTogether(actors<Lemming>().first(), actors<Lemming>().last())
        assertTrue(swallow.frames > 0f)
        assertEquals(frames, dreamer.frames)
    }

    @Test
    fun theTimeAGameSpendsInTheBackgroundIsntCounted() = heldGameTest { reading ->
        val scenes = manager<GeneratedScenes>()
        goToScene(CLIFF)
        val lemming = actors<Lemming>().first()
        reading.isWaiting = true
        scenes.goTo(VALLEY)
        advanceFrames(FRAMES_HELD)
        val frames = lemming.frames
        scenes.moveLastHeldFrameBack(by = 60_000_000_000L)
        advanceFrames(FRAMES_HELD)
        assertEquals(frames, lemming.frames)
        reading.isWaiting = false
        awaitScene(VALLEY)
    }

    @Test
    fun aFrameThatTakesNoTimeIsAnotherOne() = heldGameTest { reading ->
        goToScene(CLIFF)
        reading.isWaiting = true
        val lemming = actors<Lemming>().first()
        lemming.goal = TO_VALLEY
        lemming.way = WAY_EVERY_FRAME
        advanceFrames()
        repeat(3) { advanceByNothing() }
        assertEquals(-1f, manager<Circus>().lives)
    }

    @Test
    fun aRestartWhoseFileCantBeReadIsTriedAgainOnceASecond() = heldGameTest { reading ->
        val scenes = manager<GeneratedScenes>()
        goToScene(CLIFF)
        val (lemming, other) = actors<Lemming>()
        reading.isBroken = true
        scenes.restart()
        goOnTogether(lemming, other)
        // Later than any of this test's own frames.
        scenes.moveFailuresBack()
        val count = reading.count.get()
        lemming.way = WAY_EVERY_FRAME
        advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { reading.count.get() > count && !scenes.isReading }
        advanceFrames(FRAMES_HELD)
        assertEquals(count + 1, reading.count.get())
        reading.isBroken = false
        scenes.moveFailuresBack()
        awaitChange(scenes.sceneChanges)
    }

    @Test
    fun aRestartOnTheFrameAnotherSceneCouldntBeReadOnIsHeard() = heldGameTest { reading ->
        val scenes = manager<GeneratedScenes>()
        goToScene(CLIFF)
        val sceneChanges = scenes.sceneChanges
        reading.isBroken = true
        scenes.goTo(VALLEY)
        while (scenes.isReading) Thread.onSpinWait()
        reading.isBroken = false
        scenes.restart()
        awaitChange(sceneChanges)
        assertEquals(CLIFF, scenes.shownScene)
    }

    @Test
    fun anActorThatStaysGoesOnWhileTheSceneAfterASavedGamesIsRead() = heldGameTest { reading ->
        val progress = manager<GeneratedProgress>()
        val scenes = manager<GeneratedScenes>()
        goToScene(CLIFF)
        progress.save()
        advanceFrames(2)
        val sceneChanges = scenes.sceneChanges
        progress.load()
        awaitChange(sceneChanges)
        val lantern = place(Lantern.metadata)
        reading.isWaiting = true
        scenes.goTo(VALLEY)
        advanceFrames()
        val frames = lantern.frames
        advanceFrames(FRAMES_HELD)
        assertEquals(frames + FRAMES_HELD, lantern.frames)
        reading.isWaiting = false
        awaitScene(VALLEY)
    }

    /**
     * Nothing tells of a hand-written Actor when it was added, so it counts as leaving only until the next Scene is there.
     */
    @Test
    fun aHandWrittenActorLeavesUntilTheNextSceneIsThere() = heldGameTest { reading ->
        val scenes = manager<GeneratedScenes>()
        goToScene(CLIFF)
        val lantern = place(Lantern.metadata)
        val lemming = actors<Lemming>().first()
        val stranger = object : Actor {}
        reading.isWaiting = true
        val sceneChanges = scenes.sceneChanges
        scenes.goTo(VALLEY)
        advanceFrames()
        assertTrue(scenes.isHeld(lantern, stranger))
        reading.isWaiting = false
        // No frame passes, so those of the last Scene are held still.
        while (scenes.isReading || scenes.sceneChanges == sceneChanges) Thread.onSpinWait()
        assertTrue(scenes.isHeld(lemming))
        assertFalse(scenes.isHeld(lantern, stranger))
    }

    private companion object {
        const val FAR_AWAY = 50_000f
    }
}
