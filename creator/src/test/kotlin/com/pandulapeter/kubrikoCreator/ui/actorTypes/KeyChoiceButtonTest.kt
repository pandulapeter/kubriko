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

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class KeyChoiceButtonTest {
    private val chosen = mutableListOf<KeyChoice>()

    private fun title(key: KeyChoice) = if (key == KeyChoice.LEFT) "Left arrow" else readableKeyName(key.composeKeyName)

    @Test
    fun anEmptySearchShowsEveryKey() = assertEquals(KeyChoice.all, matchingKeys("  ", ::title))

    @Test
    fun exactMatchesComeFirstThenThoseStartingWithTheSearch() {
        val keys = matchingKeys("a", ::title)
        assertEquals(KeyChoice.A, keys.first())
        assertTrue(keys.indexOf(KeyChoice("AltLeft")) < keys.indexOf(KeyChoice.LEFT))
        assertTrue(KeyChoice.LEFT in keys)
    }

    @Test
    fun theSearchMatchesTitlesAndComposeNamesWithOrWithoutSpaces() {
        assertEquals(KeyChoice.LEFT, matchingKeys("left arrow", ::title).single())
        assertEquals(KeyChoice("PageUp"), matchingKeys("page up", ::title).first())
        assertEquals(KeyChoice("MediaPlayPause"), matchingKeys("mediaplaypause", ::title).single())
        assertEquals(emptyList(), matchingKeys("hyper", ::title))
    }

    @Test
    fun composeNamesAreMadeReadable() {
        assertEquals("Media Play Pause", readableKeyName("MediaPlayPause"))
        assertEquals("Num Pad5", readableKeyName("NumPad5"))
        assertEquals("F12", readableKeyName("F12"))
    }

    @Test
    fun nothingIsLitUntilSomethingIsTypedOrTheArrowsMove() {
        val keys = KeyChoice.all
        assertEquals(-1, litKeyIndexOf(keys, null, " "))
        assertEquals(0, litKeyIndexOf(keys, null, "a"))
        assertEquals(-1, litKeyIndexOf(emptyList(), null, "a"))
        assertEquals(keys.indexOf(KeyChoice.SPACE), litKeyIndexOf(keys, KeyChoice.SPACE, "a"))
        assertEquals(0, litKeyIndexOf(listOf(KeyChoice.A), KeyChoice.SPACE, "a"))
    }

    @Test
    fun theArrowsStepAroundTheListsEnds() {
        assertEquals(0, steppedKeyIndex(-1, 1, 5))
        assertEquals(4, steppedKeyIndex(-1, -1, 5))
        assertEquals(0, steppedKeyIndex(4, 1, 5))
        assertEquals(4, steppedKeyIndex(0, -1, 5))
        assertEquals(2, steppedKeyIndex(1, 1, 5))
        assertEquals(-1, steppedKeyIndex(-1, 1, 0))
    }

    @Test
    fun enterPicksTheClosestMatchAndTheArrowsMoveTheLitRow() = uiTest(width = 400, height = 500) {
        showing { KeyChoiceButton(key = KeyChoice.LEFT, onSelected = { chosen += it }) }
        onNodeWithText("Left arrow").performClick()
        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
        assertTrue(chosen.isEmpty(), "nothing typed or pointed at picks nothing")
        onNode(hasSetTextAction()).performTextInput("f1")
        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.DirectionDown) }
        saveSnapshot("key-choice-lit")
        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
        assertEquals(listOf(matchingKeys("f1", ::title)[1]), chosen)
    }

    @Test
    fun escapeStopsListeningInsteadOfBeingChosen() = uiTest(width = 400, height = 500) {
        showing { KeyChoiceButton(key = KeyChoice.LEFT, onSelected = { chosen += it }) }
        onNodeWithText("Left arrow").performClick()
        onNodeWithContentDescription("Choose a key by pressing it").performClick()
        onNodeWithText("Press the key…").performKeyInput { pressKey(Key.Escape) }
        onNodeWithText("Press the key…").assertDoesNotExist()
        onNode(hasSetTextAction()).assertExists()
        assertTrue(chosen.isEmpty())
        onNodeWithContentDescription("Choose a key by pressing it").performClick()
        onNodeWithText("Press the key…").performKeyInput { pressKey(Key.Spacebar) }
        assertEquals(listOf(KeyChoice.SPACE), chosen)
    }
}
