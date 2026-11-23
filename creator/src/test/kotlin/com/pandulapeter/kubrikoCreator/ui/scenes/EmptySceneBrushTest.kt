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

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onRoot
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

@OptIn(ExperimentalTestApi::class)
class EmptySceneBrushTest {

    @Test
    fun theTileIsTwoCellsEachWayLightOnItsDiagonal() {
        val pixels = checkerTile(Color.Red, Color.Blue, cell = 3).toPixelMap()
        assertEquals(6, pixels.width)
        assertEquals(6, pixels.height)
        listOf(0 to 0, 2 to 2, 3 to 3, 5 to 5).forEach { (x, y) -> assertEquals(Color.Red, pixels[x, y], "$x, $y") }
        listOf(3 to 0, 5 to 2, 0 to 3, 2 to 5).forEach { (x, y) -> assertEquals(Color.Blue, pixels[x, y], "$x, $y") }
    }

    @Test
    fun anEmptySceneIsNeitherWhiteNorBlackSoActorsOfEitherShow() = uiTest {
        showing { Box(Modifier.fillMaxSize().background(rememberEmptySceneBrush())) }
        saveSnapshot("empty-scene")
        val pixels = onRoot().captureToImage().toPixelMap()
        val colors = (0 until pixels.width step 3).flatMap { x -> (0 until pixels.height step 3).map { y -> pixels[x, y] } }.toSet()
        assertEquals(2, colors.size, colors.toString())
        colors.forEach { color ->
            assertNotEquals(Color.White, color)
            assertNotEquals(Color.Black, color)
        }
    }
}
