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

import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.template.CreationProgress
import com.pandulapeter.kubrikoCreator.template.CreationStep
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

@OptIn(ExperimentalTestApi::class)
class CreatingProjectScreenTest {
    private val timeSource = TestTimeSource()
    private val startedAt = timeSource.markNow()
    private var cancelled = 0

    /**
     * The clock is driven by hand, since the time shown changes for as long as the screen is there.
     */
    private fun ComposeUiTest.showingProgress(progress: CreationProgress?, isWaitingForPreviousProject: Boolean = false) {
        mainClock.autoAdvance = false
        showing {
            CreatingProjectScreen(
                directoryName = "my-game",
                progress = progress,
                startedAt = startedAt,
                isWaitingForPreviousProject = isWaitingForPreviousProject,
                onCancel = { cancelled++ },
            )
        }
        mainClock.advanceTimeByFrame()
    }

    @Test
    fun aProjectBeingCreatedCanBeCancelled() = uiTest(width = 600, height = 400) {
        showingProgress(progress = null)
        onNodeWithText("Creating my-game…").assertExists()
        onNodeWithText("Cancel").performClick()
        assertEquals(1, cancelled)
    }

    @Test
    fun theStepAndTheTimeItHasTakenAreShown() = uiTest(width = 600, height = 400) {
        showingProgress(CreationProgress(CreationStep.GENERATING_CODE))
        onNodeWithText("Generating the game's code").assertExists()
        onNodeWithText("0 s").assertExists()
        timeSource += 12.seconds
        mainClock.advanceTimeBy(1_100)
        onNodeWithText("12 s").assertExists()
        saveSnapshot("creating-project")
        timeSource += 60.seconds
        mainClock.advanceTimeBy(1_100)
        onNodeWithText("1 min 12 s").assertExists()
    }

    @Test
    fun aDownloadShowsItsFileAndABar() = uiTest(width = 600, height = 400) {
        timeSource += 72.seconds
        showingProgress(CreationProgress(CreationStep.DOWNLOADING_GRADLE, detail = "gradle-9.9.4-bin.zip", fraction = 0.4f))
        onNodeWithText("Setting up Gradle, which downloads itself for the first project\ngradle-9.9.4-bin.zip").assertExists()
        onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo(0.4f, 0f..1f))).assertExists()
        saveSnapshot("creating-project-download")
    }

    @Test
    fun waitingForThePreviousProjectIsSaid() = uiTest(width = 600, height = 400) {
        showingProgress(progress = null, isWaitingForPreviousProject = true)
        onNodeWithText("Waiting for the previous project to close").assertExists()
    }
}
