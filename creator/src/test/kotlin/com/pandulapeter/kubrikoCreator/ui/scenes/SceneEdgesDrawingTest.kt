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

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PixelMap
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.theme.ThemeChoice
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

/**
 * What the Scene editor draws around a Scene, over plain white, with 0, 0 in the middle of the canvas.
 */
@OptIn(ExperimentalTestApi::class)
class SceneEdgesDrawingTest {
    private fun drawing(edges: SceneEdges, theme: ThemeChoice, check: (pixels: PixelMap, centerX: Int, centerY: Int) -> Unit) = uiTest(width = 400, height = 300) {
        showing(theme) {
            val style = rememberSceneEdgesStyle(isViewOfWindow = false)
            Canvas(Modifier.testTag(CANVAS).fillMaxSize().background(Color.White)) {
                drawSceneEdges(edges, style) { it + Offset(size.width / 2, size.height / 2) }
            }
        }
        val pixels = onNodeWithTag(CANVAS).captureToImage().toPixelMap()
        check(pixels, pixels.width / 2, pixels.height / 2)
    }

    @Test
    fun onlyWhatIsOutsideTheScenesBoundsIsDimmed() = listOf(ThemeChoice.LIGHT, ThemeChoice.DARK).forEach { theme ->
        drawing(SceneEdges(bounds = Rect(-100f, -60f, 100f, 60f), view = null), theme) { pixels, centerX, centerY ->
            assertEquals(Color.White, pixels[centerX + 50, centerY + 30], "$theme: inside")
            val outside = listOf(pixels[centerX - 110, centerY + 30], pixels[centerX + 110, centerY + 30], pixels[centerX + 50, centerY + 70], pixels[centerX + 90, 2])
            assertEquals(1, outside.toSet().size, "$theme: every side alike")
            assertNotEquals(Color.White, outside.first(), "$theme: outside")
        }
    }

    @Test
    fun theOriginIsMarkedAndNothingIsDimmedInASceneWithoutBounds() = drawing(SceneEdges(bounds = null, view = null), ThemeChoice.LIGHT) { pixels, centerX, centerY ->
        assertNotEquals(Color.White, pixels[centerX, centerY])
        assertEquals(Color.White, pixels[centerX + 50, centerY + 30])
        assertEquals(Color.White, pixels[2, 2])
    }

    private companion object {
        const val CANVAS = "canvas"
    }
}
