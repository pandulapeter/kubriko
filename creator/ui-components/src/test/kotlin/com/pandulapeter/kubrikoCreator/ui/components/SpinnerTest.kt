/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.components

import androidx.compose.foundation.layout.size
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class SpinnerTest {

    @Test
    fun aSpinnerTurnsWithoutRedrawingOnEveryFrame() = uiTest(width = 60, height = 60) {
        var draws = 0
        showing { Spinner(Modifier.testTag("spinner").drawBehind { draws++ }.size(40.dp)) }
        fun shown() = onNodeWithTag("spinner").captureToImage().toPixelMap().buffer
        waitForIdle()
        onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertExists()
        saveSnapshot("spinner")
        val before = shown()
        val drawsBefore = draws
        mainClock.advanceTimeBy(1_050)
        assertFalse(before.contentEquals(shown()), "The spinner turned.")
        assertTrue(draws - drawsBefore <= 13, "Drawn ${draws - drawsBefore} times in a second.")
    }
}
