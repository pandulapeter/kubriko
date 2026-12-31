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

import com.example.playable.generated.GeneratedScenes
import com.example.playable.generated.Lemming
import com.example.playable.generated.Marble
import com.pandulapeter.kubriko.collision.Collidable
import com.pandulapeter.kubriko.collision.CollisionDetector
import com.pandulapeter.kubriko.collision.CollisionManager
import com.pandulapeter.kubriko.gameTesting.GameTest
import com.pandulapeter.kubriko.manager.StateManager
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

internal const val CLIFF = "Cliff"
internal const val VALLEY = "Valley"
internal const val HEATH = "Heath"
internal const val TO_VALLEY = 2f
internal const val WAY_EVERY_FRAME = 1f
internal const val FRAMES_HELD = 20

/**
 * Plays a game whose Scenes are read as [block] has it.
 */
internal fun heldGameTest(block: GameTest.(WallReading) -> Unit) {
    // Played first, as one game can't play within another's test.
    check(marblePlaces.isNotEmpty())
    val reading = WallReading()
    try {
        playableGameTest(metadata = reading.metadata) { block(reading) }
    } finally {
        reading.isWaiting = false
    }
}

/**
 * Waits until the collision plugin knows the Actors that touch others, and those they touch. It lists them on threads of its own, for
 * which a display's frames leave it time, but a test's don't, so the game is paused meanwhile: whoever moved on would go through them.
 */
internal fun GameTest.awaitCollisions() {
    val collisions = manager<CollisionManager>()
    val state = manager<StateManager>()
    state.updateIsRunning(false)
    advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) {
        collisions.collisionDetectors.value.toSet() == allActors().filterIsInstance<CollisionDetector>().toSet() &&
            collisions.collidables.value.toSet() == allActors().filterIsInstance<Collidable>().toSet()
    }
    state.updateIsRunning(true)
}

/**
 * Plays until a Scene after the one [sceneChanges] counts is settled, which may be the same again.
 */
internal fun GameTest.awaitChange(sceneChanges: Int) {
    val scenes = manager<GeneratedScenes>()
    advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { scenes.sceneChanges > sceneChanges && scenes.isSceneSettled }
}

/**
 * Plays until [first] and [second] are updated again, which happens to both on the same frame, and holds three frames later still.
 */
internal fun GameTest.goOnTogether(first: Lemming, second: Lemming) {
    val difference = first.frames - second.frames
    val frames = first.frames
    advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) {
        assertEquals(difference, first.frames - second.frames)
        first.frames > frames
    }
    val framesNow = first.frames
    advanceFrames(3)
    assertEquals(framesNow + 3f, first.frames)
    assertEquals(difference, first.frames - second.frames)
}

/**
 * Makes the Actors held now have been for as long as they are at most.
 */
internal fun GeneratedScenes.hasBeenHeldForTenSeconds() = fieldOf("_heldForInNanoseconds").setLong(this, 10_000_000_000L)

/**
 * Makes [by] have passed since the last frame of a hold, as while a phone shows another app.
 */
internal fun GeneratedScenes.moveLastHeldFrameBack(by: Long) = fieldOf("_lastHeldFrame").run { setLong(this@moveLastHeldFrameBack, getLong(this@moveLastHeldFrameBack) - by) }

/**
 * Makes it long enough since a Scene couldn't be read for it to be looked for again.
 */
@Suppress("UNCHECKED_CAST")
internal fun GeneratedScenes.moveFailuresBack() {
    val failures = fieldOf("_failedScenes").get(this) as MutableMap<String, TimeSource.Monotonic.ValueTimeMark>
    failures.keys.toList().forEach { failures[it] = failures.getValue(it) - 2.seconds }
}

/**
 * How many Scenes were asked for, whatever became of them.
 */
internal val GeneratedScenes.loadCount get() = fieldOf("_loads").getInt(this)

/**
 * Whether a Scene is being read, or waits to be.
 */
internal val GeneratedScenes.isReading get() = fieldOf("loading").get(this) != null

/**
 * Plays a frame that takes no time, as the second of two a display reports at once. The kit's own always take some.
 */
internal fun GameTest.advanceByNothing() {
    GameTest::class.java.getDeclaredMethod("advance", Int::class.java).apply { isAccessible = true }.invoke(this, 0)
}

internal const val MARBLE_Y = 2_000f

/**
 * Where a Marble is after each of its frames where no Scene ever ends, which is where it has to be after as many of them however many
 * Scenes ended meanwhile, since each has the same cliffs and turf.
 */
internal val marblePlaces: List<SceneOffset> by lazy {
    val places = mutableListOf<SceneOffset>()
    playableGameTest {
        goToScene(CLIFF)
        val marble = place(Marble.metadata, y = MARBLE_Y)
        awaitCollisions()
        repeat(MARBLE_FRAMES) {
            if (marble.frames.toInt() == places.size) places += marble.body.position
            advanceFrames()
        }
    }
    places
}

private const val MARBLE_FRAMES = 1_500

private fun fieldOf(name: String) = GeneratedScenes::class.java.getDeclaredField(name).apply { isAccessible = true }
