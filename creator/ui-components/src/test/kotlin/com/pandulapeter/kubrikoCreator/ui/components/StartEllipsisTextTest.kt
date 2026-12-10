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

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class StartEllipsisTextTest {

    @Test
    fun aTextThatFitsIsShownWhole() {
        assertEquals("/games/breakout", cutAtStart("/games/breakout", keptLength = 0) { it.length <= 15 })
    }

    @Test
    fun aTextThatDoesNotFitLosesItsStart() {
        assertEquals("…breakout", cutAtStart("/Users/someone/games/breakout", keptLength = 0) { it.length <= 9 })
        assertEquals("…", cutAtStart("/Users/someone/games/breakout", keptLength = 0) { it.length <= 1 })
    }

    @Test
    fun theStartThatIsKeptStaysBeforeTheEllipsis() {
        assertEquals("Not found: …breakout", cutAtStart("Not found: /Users/someone/games/breakout", keptLength = 11) { it.length <= 20 })
        assertEquals("Not found: …", cutAtStart("Not found: /Users/someone/games/breakout", keptLength = 11) { it.length <= 3 })
        assertEquals("ab…", cutAtStart("ab", keptLength = 5) { false })
    }

    @Test
    fun aCharacterMadeOfTwoIsNeverCutInHalf() {
        assertEquals("…b", cutAtStart("aaaa😀b", keptLength = 0) { it.length <= 3 })
    }

    @Test
    fun aPathInANarrowColumnShowsItsEnd() = uiTest(width = 320, height = 80) {
        showing {
            Column(Modifier.width(240.dp)) {
                StartEllipsisText(text = "/Users/someone/Documents/projects/games/breakout")
                StartEllipsisText(text = "Not found: /Users/someone/Documents/projects/games/pong", keptLength = 11)
                StartEllipsisText(text = "/games/short")
            }
        }
        onNodeWithText("/games/short").assertExists()
        onNodeWithText("breakout", substring = true).assertTextStartsWithEllipsis()
        onNodeWithText("Not found: …", substring = true).assertExists()
        saveSnapshot("start-ellipsis-text")
    }

    private fun SemanticsNodeInteraction.assertTextStartsWithEllipsis() {
        val texts = fetchSemanticsNode().config[SemanticsProperties.Text].map { it.text }
        assertEquals(true, texts.single().let { it.startsWith("…") && it.endsWith("/games/breakout") }, "Shown: $texts")
    }
}
