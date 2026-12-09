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

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class FoldedPaletteTest {
    private val ball = ActorTypeDefinition(name = "Ball", events = listOf(EventDefinition(EventType.EVERY_FRAME)))

    @Test
    fun theFoldedPaletteKeepsItsCategoryWhileAnotherTabIsShown() = uiTest(width = 480, height = 600) {
        showing {
            BlockTypeEditor(
                definition = ball,
                scope = BlockScope.of(ball, listOf(ball)),
                sprites = SpriteChoices(),
                inheritance = Inheritance(),
                isChangedByHand = false,
                onCommand = { _, _ -> },
                currentDefinition = { ball },
                onCommandIfValid = { null },
                onTypeSelected = {},
            )
        }
        onAllNodesWithText("Blocks").onFirst().performClick()
        waitForIdle()
        onNodeWithContentDescription("Flow").performClick()
        waitForIdle()
        onNodeWithText("Flow").assertExists()
        onAllNodesWithText("Events").onFirst().performClick()
        waitForIdle()
        onAllNodesWithText("Blocks").onFirst().performClick()
        waitForIdle()
        onNodeWithText("Flow").assertExists()
    }
}
