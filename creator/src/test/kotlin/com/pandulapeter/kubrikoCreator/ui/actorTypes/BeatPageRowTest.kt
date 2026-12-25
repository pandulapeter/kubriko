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

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.screenplay.MentionIndex
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.screenplay.LocalMentionedIn
import com.pandulapeter.kubrikoCreator.ui.screenplay.MentionedIn
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class BeatPageRowTest {

    @Test
    fun aPageIsChosenAndOpened() = uiTest(width = 500, height = 320) {
        val opened = mutableListOf<String>()
        var page by mutableStateOf<String?>(null)
        showing {
            CompositionLocalProvider(LocalMentionedIn provides MentionedIn(File("."), MentionIndex(pages = listOf("README", "acts/first"))) { opened += it }) {
                BeatPageRow(page = page, onSelected = { page = it })
            }
        }
        onNodeWithContentDescription("Open the page").assertDoesNotExist()
        onNodeWithText("No page").performClick()
        waitForIdle()
        onNodeWithText("acts/first").performClick()
        waitForIdle()
        assertEquals("acts/first", page)
        saveSnapshot("beat-page")
        onNodeWithContentDescription("Open the page").performClick()
        assertEquals(listOf("acts/first"), opened)
    }

    @Test
    fun aPageThatIsGoneIsSaidToBeAndNothingShowsWithoutPages() = uiTest(width = 500, height = 320) {
        var page by mutableStateOf<String?>("gone")
        var pages by mutableStateOf<List<String>?>(null)
        showing {
            CompositionLocalProvider(LocalMentionedIn provides MentionedIn(File("."), MentionIndex(pages = pages)) {}) {
                BeatPageRow(page = page, onSelected = { page = it })
            }
        }
        onNodeWithText("Described on").assertExists()
        onNodeWithText("gone").assertExists()
        onNodeWithContentDescription("Open the page").assertExists()
        pages = emptyList()
        waitForIdle()
        onNodeWithText("gone").assertDoesNotExist()
        onNodeWithText("gone", substring = true).assertExists()
        onNodeWithContentDescription("Open the page").assertDoesNotExist()
        page = null
        waitForIdle()
        onNodeWithText("Described on").assertDoesNotExist()
    }
}
