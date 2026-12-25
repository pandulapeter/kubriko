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

import com.example.playable.generated.Guard
import com.example.playable.generated.KubrikoWiring
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Plays the playable fixture's game at all: what each subject's types do is in the tests named for the subject.
 */
class PlayableGameTest {

    @Test
    fun aPlacedActorIsInTheGameAndItsEventsRun() = playableGameTest {
        val guard = place(Guard.metadata, x = 100f)
        assertEquals(listOf(guard), actors<Guard>())
        guard.noise = 1f
        advanceFrames(3)
        assertEquals(Guard.STATE_ALERT, guard.currentState)
        assertEquals(100f, guard.body.position.x.raw)
        assertNoFrameAllocates()
    }

    @Test
    fun aRunningGameIsKnownToKubrikoCreatorUntilItEnds() {
        playableGameTest {
            assertEquals(listOf(kubriko), KubrikoWiring.runningInstances)
        }
        assertEquals(emptyList(), KubrikoWiring.runningInstances)
    }
}
