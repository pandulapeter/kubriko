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
import com.example.playable.generated.Herald
import com.example.playable.generated.Heralds
import com.example.playable.generated.Pebble
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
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
    }
}
