/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.generated

import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.testFixtures.awaitProcessed
import com.pandulapeter.kubriko.testFixtures.measureAllocatedBytesPerRun
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

/**
 * Runs the Marker every generated game's Scenes can place, as `codegen/SceneMarker.kt` among core's resources has it.
 */
class SceneMarkerTest {
    private fun marker(name: String, x: Float, y: Float) = SceneMarker.metadata.instantiate(SceneOffset(x.sceneUnit, y.sceneUnit)).restore().also { it.actorName = name }

    @Test
    fun theNearestMarkerOfTheNameStillInTheSceneIsFound() = newManualKubriko(GeneratedActorLists()).use { game ->
        val far = marker("exit", 100f, 0f)
        val near = marker("exit", 10f, 0f)
        val other = marker("door", 1f, 0f)
        game.actorManager.add(far, near, other)
        game.actorManager.awaitProcessed()
        val markers = game.kubriko.get<GeneratedActorLists>().of<SceneMarker>("SceneMarker")
        assertSame(near, SceneMarker.nearest(markers, "exit", 0f, 0f))
        assertSame(far, SceneMarker.nearest(markers, "exit", 90f, 0f))
        assertNull(SceneMarker.nearest(markers, "", 0f, 0f), "One without a name is never found.")
        assertNull(SceneMarker.nearest(markers, "window", 0f, 0f))
        assertTrue(measureAllocatedBytesPerRun { SceneMarker.nearest(markers, "exit", 0f, 0f) } < 1.0, "Finding one allocates.")
        game.actorManager.remove(near)
        game.actorManager.awaitProcessed()
        assertTrue(near.isRemoved)
        assertSame(far, SceneMarker.nearest(listOf(near, far), "exit", 0f, 0f), "A removed one is skipped.")
    }

    @Test
    fun itSavesItsPositionAndName() {
        val state = marker("exit", 3f, 4f).save()
        assertEquals("""{"body":{"position":{"x":3.0,"y":4.0}},"actorName":"exit"}""", state.serialize())
        val restored = SceneMarker.metadata.deserializeState(state.serialize()).restore()
        assertEquals("exit", restored.actorName)
        assertEquals(SceneOffset(3f.sceneUnit, 4f.sceneUnit), restored.body.position)
    }
}
