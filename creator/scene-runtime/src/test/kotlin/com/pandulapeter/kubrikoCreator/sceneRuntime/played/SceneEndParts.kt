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

import com.example.playable.generated.Acrobat
import com.example.playable.generated.GeneratedScenes
import com.example.playable.generated.Lemming
import com.example.playable.generated.Wall
import com.pandulapeter.kubriko.collision.CollisionManager
import com.pandulapeter.kubriko.gameTesting.GameTest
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
    val reading = WallReading()
    try {
        playableGameTest(metadata = reading.metadata) { block(reading) }
    } finally {
        reading.isWaiting = false
    }
}

/**
 * Plays until the collision plugin knows the Actors that touch a Wall, and the Walls, which it lists on threads of its own.
 */
internal fun GameTest.awaitCollisions() = advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) {
    val collisions = manager<CollisionManager>()
    val touching = collisions.collisionDetectors.value.filter { it is Lemming || it is Acrobat }
    touching.toSet() == allActors().filter { it is Lemming || it is Acrobat }.toSet() &&
        collisions.collidables.value.filterIsInstance<Wall>().toSet() == actors<Wall>().toSet()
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

private fun fieldOf(name: String) = GeneratedScenes::class.java.getDeclaredField(name).apply { isAccessible = true }
