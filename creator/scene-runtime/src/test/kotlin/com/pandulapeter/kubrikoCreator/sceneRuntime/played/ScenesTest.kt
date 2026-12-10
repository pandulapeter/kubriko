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
import com.example.playable.generated.Pebble
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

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

    private companion object {
        const val ARENA = "Arena"
        const val FIELD = "Field"
    }
}
