/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class PulsingTest {

    @Test
    fun aPulseGoesDownToItsMinimumAndBack() {
        listOf(0L to 1f, 600L to 0.7f, 1_200L to 0.4f, 1_800L to 0.7f, 2_400L to 1f).forEach { (elapsed, alpha) ->
            assertEquals(alpha, pulseAlpha(elapsed, minimumAlpha = 0.4f, halfPeriodInMilliseconds = 1_200), absoluteTolerance = 0.001f)
        }
    }

    @Test
    fun pulsingFadesWithoutComposingAgainAndStopsFullyShown() = uiTest(width = 40, height = 40) {
        var isPulsing by mutableStateOf(true)
        var compositions = 0
        showing {
            Box(Modifier.background(Color.Black).testTag("icon").pulsing(isPulsing, minimumAlpha = 0.4f, halfPeriodInMilliseconds = 1_200).drawBehind { drawRect(Color.White) }.size(20.dp))
            SideEffect { compositions++ }
        }
        fun shown() = onNodeWithTag("icon").captureToImage().let { image -> IntArray(1).also { image.readPixels(it, startX = 10, startY = 10, width = 1, height = 1) }[0] and 0xFF }
        waitForIdle()
        val composed = compositions
        assertEquals(255, shown())
        mainClock.advanceTimeBy(1_250)
        waitForIdle()
        assertTrue(shown() in 95..115, "Faded to the minimum: ${shown()}")
        assertEquals(composed, compositions)
        isPulsing = false
        waitForIdle()
        assertEquals(255, shown())
    }
}
