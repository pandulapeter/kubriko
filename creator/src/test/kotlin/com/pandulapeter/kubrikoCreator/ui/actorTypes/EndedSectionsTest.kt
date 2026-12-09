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
import androidx.compose.ui.test.onNodeWithText
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class EndedSectionsTest {

    @Test
    fun eachEndNamesTheSectionItEnds() {
        val blocks = listOf(
            BlockDefinition.Repeat(times = NumberValue.Fixed(2f)),
            BlockDefinition.If(),
            BlockDefinition.Else,
            BlockDefinition.End,
            BlockDefinition.Log("inside the repeat"),
            BlockDefinition.End,
            BlockDefinition.End,
        )
        assertEquals(
            listOf(null, null, null, BlockKind.IF, null, BlockKind.REPEAT, null),
            endedSectionsOf(blocks, BlockNesting.of(blocks).first),
        )
    }

    @Test
    fun anEndBlockSaysWhatItEnds() = uiTest(width = 1200, height = 500) {
        val event = EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.WithActors(), BlockDefinition.Log("inside"), BlockDefinition.End, BlockDefinition.End))
        val ball = ActorTypeDefinition(name = "Ball", events = listOf(event))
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
        onNodeWithText("End of With Actors").assertExists()
        onNodeWithText("This End does nothing", substring = true).assertExists()
        saveSnapshot("ended-sections")
    }
}
