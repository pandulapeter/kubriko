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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.theme.ThemeChoice
import com.pandulapeter.kubrikoCreator.workspace.GameStartWait
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class GameStartWaitingNoticeTest {

    @Test
    fun aGameThatWaitsIsPlayedNowOrLaterOrNotAtAll() = listOf(ThemeChoice.LIGHT, ThemeChoice.DARK).forEach { theme ->
        uiTest(width = 900, height = 80) {
            val chosen = mutableListOf<String>()
            var wait by mutableStateOf(GameStartWait(isAssistantAtWork = true))
            showing(theme) {
                GameStartWaitingNotice(
                    wait = wait,
                    isGamePlaying = false,
                    onPlayNow = { chosen += "now" },
                    onPlayOnceAssistantIsDone = { chosen += "later" },
                    onStop = { chosen += "stop" },
                )
            }
            onNodeWithText("The game's code changed before it could start.")
                .assertIsDisplayed()
                .assert(SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite))
            saveSnapshot("game-start-waiting-${theme.name.lowercase()}")
            listOf("Play now", "Play once the assistant is done", "Stop").forEach { onNodeWithText(it).performClick() }
            assertEquals(listOf("now", "later", "stop"), chosen)
            wait = wait.copy(startsOnceAssistantIsDone = true)
            waitForIdle()
            onNodeWithText("The game starts once the assistant is done.").assertIsDisplayed()
            onNodeWithText("Play once the assistant is done").assertDoesNotExist()
            onNodeWithText("Play now").assertIsDisplayed()
            saveSnapshot("game-start-waiting-for-assistant-${theme.name.lowercase()}")
        }
    }

    @Test
    fun whileTheGameBeforeItPlaysItStartsAgainAndStoppingEndsThatToo() = uiTest(width = 900, height = 80) {
        var stops = 0
        var wait by mutableStateOf(GameStartWait(isAssistantAtWork = true))
        showing { GameStartWaitingNotice(wait = wait, isGamePlaying = true, onPlayNow = {}, onPlayOnceAssistantIsDone = {}, onStop = { stops++ }) }
        onNodeWithText("The game's code changed before it could start again.").assertIsDisplayed()
        saveSnapshot("game-start-again-waiting")
        onNodeWithText("Stop the game").performClick()
        assertEquals(1, stops)
        wait = wait.copy(startsOnceAssistantIsDone = true)
        waitForIdle()
        onNodeWithText("The game starts again once the assistant is done.").assertIsDisplayed()
        wait = GameStartWait(isUncompared = true)
        waitForIdle()
        onNodeWithText("may have changed before it could start again.", substring = true).assertIsDisplayed()
    }

    @Test
    fun whereNothingCanBeToldNothingIsSaidToHaveChanged() = uiTest(width = 640, height = 100) {
        showing { GameStartWaitingNotice(wait = GameStartWait(isUncompared = true), isGamePlaying = false, onPlayNow = {}, onPlayOnceAssistantIsDone = {}, onStop = {}) }
        onNodeWithText("Some of the project can't be read, so the game's code may have changed before it could start.").assertIsDisplayed()
        onNodeWithText("Play once the assistant is done").assertDoesNotExist()
        saveSnapshot("game-start-waiting-uncompared")
    }
}
