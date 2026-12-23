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

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.context.RelationPlace
import com.pandulapeter.kubrikoCreator.context.UsagePlace
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class PlaceTextsTest {

    @Test
    fun aPlaceOfATypeCountsItsEventsAndBlocksFromOne() = uiTest {
        showing {
            Column {
                Text(typePlaceText("Ball"))
                Text(typePlaceText("Ball", eventIndex = 1))
                Text(typePlaceText("Ball", eventIndex = 1, blockIndex = 0))
                Text(typePlaceText(ProjectCustomBlocks.TYPE_NAME, eventIndex = 0))
            }
        }
        onNodeWithText("Ball").assertExists()
        onNodeWithText("Ball, Event 2").assertExists()
        onNodeWithText("Ball, Event 2, Block 1").assertExists()
        onNodeWithText("Shared custom Blocks, Event 1").assertExists()
    }

    @Test
    fun aUsageAndAnAiStepWordTheSamePlaceTheSameWay() = uiTest {
        showing {
            Column {
                Text(UsagePlace.InModel(RelationPlace.Type("Ball", 1, 0)).text())
                Text(CommandTarget.BlockType("Ball", 1, 0).description())
            }
        }
        onAllNodesWithText("Ball, Event 2, Block 1").assertCountEquals(2)
    }
}
