/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.scenes

import androidx.compose.ui.geometry.Rect
import com.pandulapeter.kubrikoCreator.project.AspectRatio
import com.pandulapeter.kubrikoCreator.project.GameSettings
import com.pandulapeter.kubrikoCreator.scenes.SceneSettingsState
import kotlin.test.Test
import kotlin.test.assertEquals

class SceneEdgesTest {
    private val settings = SceneSettingsState.Values(x = 100f, y = -50f, width = 2000f, height = 1000f, cameraX = 300f, cameraY = 20f)

    @Test
    fun aGameWithASizeOfItsOwnShowsThatMuchAroundWhereTheCameraStarts() {
        listOf(AspectRatio.FIXED, AspectRatio.STRETCHED).forEach { ratio ->
            assertEquals(
                SceneEdges(bounds = Rect(-900f, -550f, 1100f, 450f), view = Rect(-20f, -160f, 620f, 200f)),
                sceneEdgesOf(settings, GameSettings(aspectRatio = ratio, viewportWidth = 640f, viewportHeight = 360f), pixelsPerDp = 2f),
            )
        }
    }

    @Test
    fun aGameThatFollowsItsWindowShowsWhatTheWindowItOpensHolds() {
        val none = GameSettings(viewportWidth = 1600f, viewportHeight = 1140f)
        assertEquals(SceneEdges(bounds = null, view = Rect(-400f, -285f, 400f, 285f), isViewOfWindow = true), sceneEdgesOf(null, none, pixelsPerDp = 1f))
        assertEquals(Rect(-800f, -570f, 800f, 570f), sceneEdgesOf(null, none, pixelsPerDp = 2f).view, "a scene unit is a pixel")
        assertEquals(Rect(-800f, -570f, 800f, 570f), sceneEdgesOf(null, none.copy(aspectRatio = AspectRatio.FIT_HORIZONTAL), pixelsPerDp = 1f).view)
        assertEquals(Rect(-800f, -570f, 800f, 570f), sceneEdgesOf(null, none.copy(aspectRatio = AspectRatio.FIT_VERTICAL), pixelsPerDp = 1f).view)
    }

    @Test
    fun aViewThatIsTheBoundsOrIsntKnownIsntDrawn() {
        assertEquals(SceneEdges(Rect(-900f, -550f, 1100f, 450f), view = null), sceneEdgesOf(settings.copy(fitsView = true), GameSettings(), pixelsPerDp = 1f))
        assertEquals(SceneEdges(bounds = null, view = null), sceneEdgesOf(null, game = null, pixelsPerDp = 1f))
    }

    @Test
    fun dashesStayWhereTheyAreOnASideThatStartsOffTheCanvas() {
        assertEquals(12f, visibleStart(12f, period = 10f))
        assertEquals(-5f, visibleStart(-25f, period = 10f))
        assertEquals(-6f, visibleStart(-26f, period = 10f))
        assertEquals(0f, visibleStart(-30f, period = 10f))
    }
}
