/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

@OptIn(ExperimentalTestApi::class)
class ArrivalsTest {
    @Test
    fun onlyRowsAddedAfterTheListWasShownFadeIn() = uiTest(width = 200, height = 200) {
        var count by mutableIntStateOf(1)
        showing {
            val arrivals = rememberArrivals()
            Column {
                repeat(count) { index ->
                    key(index) { Box(Modifier.testTag("row$index").fadesInOnArrival(arrivals).size(20.dp).background(Color.Red)) }
                }
            }
        }
        waitForIdle()
        assertEquals(Color.Red, centerOf("row0"), "what the list is first shown with is there at once")
        mainClock.autoAdvance = false
        count = 2
        mainClock.advanceTimeByFrame()
        mainClock.advanceTimeByFrame()
        assertNotEquals(Color.Red, centerOf("row1"), "an added row is still fading in")
        mainClock.autoAdvance = true
        waitForIdle()
        assertEquals(Color.Red, centerOf("row1"))
    }

    private fun androidx.compose.ui.test.ComposeUiTest.centerOf(tag: String) = onNodeWithTag(tag).captureToImage().toPixelMap().let { it[it.width / 2, it.height / 2] }
}
