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

import com.example.playable.generated.Finder
import com.example.playable.generated.GeneratedScenes
import com.example.playable.generated.Herald
import com.example.playable.generated.Heralds
import com.example.playable.generated.Pebble
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.logger.Logger
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.types.SceneOffset
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * Plays the Scenes of `ScenesTypes`: going to one, and what the Actors of the Scene before it can still do.
 */
class ScenesTest {

    @Test
    fun aSceneGoneToIsShownWithItsActorsInPlaceOfTheLastOnes() = playableGameTest {
        val scenes = manager<GeneratedScenes>()
        assertNull(scenes.shownScene)
        goToScene(ARENA)
        assertEquals(10f, actor<Pebble>().body.position.x.raw)
        goToScene(FIELD)
        assertEquals(20f, actor<Pebble>().body.position.x.raw)
        assertEquals(FIELD, scenes.currentScene)
        assertNoFrameAllocates()
        assertEquals(FIELD, scenes.shownScene)
    }

    @Test
    fun anActorOfTheLastSceneAddedAfterTheChangeNeitherReachesTheNextNorLeavesItWhilePlaying() = playableGameTest {
        val heralds = manager<Heralds>()
        goToScene(ARENA)
        val removed = place(Herald.metadata)
        advanceFrames()
        assertEquals(1f, heralds.heard)
        remove(removed)
        advanceFrames()
        assertEquals(1f, heralds.heraldsRemoved, "A Herald removed while its Scene plays.")
        place(Herald.metadata)
        advanceFrames()
        assertEquals(2f, heralds.heard)
        val scenes = manager<GeneratedScenes>()
        kubriko.get<ActorManager>().add(SceneChangeAwaiter(scenes), Herald.metadata.instantiate(SceneOffset.Zero).restore())
        goToScene(FIELD)
        advanceFrames(2)
        assertEquals(2f, heralds.heard, "The Herald queued before the change sends nothing to the next Scene.")
        assertEquals(1f, heralds.heraldsRemoved, "Both Heralds left with their Scene.")
        assertNoFrameAllocates()
        assertEquals(2f, heralds.heard)
    }

    @Test
    fun aSceneAskedForEveryFrameThatCantBeLoadedIsReportedOnceAndReadAgainOnlyASecondLater() = playableGameTest {
        val scenes = manager<GeneratedScenes>()
        val startedAsking = TimeSource.Monotonic.markNow()
        place(Finder.metadata)
        advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { failuresOf(APPEARING) > 0 }
        repeat(60) {
            advanceFrames()
            // It failed after the asking started, so less than a second since then is less than a second since it failed.
            if (startedAsking.elapsedNow() < 1.seconds) assertNotEquals(APPEARING, scenes.currentScene, "Not read again within a second.")
        }
        assertEquals(1, failuresOf(APPEARING))
        val file = File(System.getProperty("kubrikoCreator.appearingResources"), "composeResources/com.example.playable.resources/files/scenes/$APPEARING.json")
        file.parentFile.mkdirs()
        file.writeText("""[{"typeId":"Pebble","state":"{\"body\":{\"position\":{\"x\":30.0,\"y\":0.0}}}"}]""")
        try {
            awaitScene(APPEARING)
        } finally {
            file.delete()
        }
        assertTrue(startedAsking.elapsedNow() >= 1.seconds, "Found only once a second passed since it couldn't be read.")
        assertEquals(30f, actor<Pebble>().body.position.x.raw)
        assertEquals(1, failuresOf(APPEARING))
        assertNoFrameAllocates()
    }

    @Test
    fun aSceneThatCantBeLoadedLeavesTheSceneShownToBeRestarted() = playableGameTest {
        val scenes = manager<GeneratedScenes>()
        goToScene(ARENA)
        val pebble = actor<Pebble>()
        scenes.goTo(MISSING)
        advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { failuresOf(MISSING) > 0 }
        assertEquals(ARENA, scenes.currentScene)
        scenes.restart()
        advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { actors<Pebble>().singleOrNull().let { it != null && it !== pebble } }
        assertNotSame(pebble, actor<Pebble>())
        assertEquals(ARENA, scenes.shownScene)
        assertNoFrameAllocates()
        assertEquals(1, failuresOf(MISSING))
    }

    private fun failuresOf(scene: String) = Logger.logs.value.count { it.message == "The Scene $scene couldn't be loaded." }

    /**
     * Holds Kubriko's thread as it is added, until [scenes] counted a Scene change, so the Actors queued after it are added
     * only once the next Scene is being started, as an Actor queued just before a change may be.
     */
    private class SceneChangeAwaiter(private val scenes: GeneratedScenes) : Actor {
        private val sceneChanges = scenes.sceneChanges

        override fun onAdded(kubriko: Kubriko) {
            val giveUp = TimeSource.Monotonic.markNow() + 5.seconds
            while (scenes.sceneChanges == sceneChanges && giveUp.hasNotPassedNow()) Thread.onSpinWait()
        }
    }

    private companion object {
        const val ARENA = "Arena"
        const val FIELD = "Field"
        const val APPEARING = "Appearing"
        const val MISSING = "Missing"
    }
}
