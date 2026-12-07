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

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class IfParametersTest {
    private val sees = KotlinWord("game.sees", receiver = null, path = "Words.kt", parameters = emptyList(), sentence = "it sees the player", result = CustomBlockResult.TOGGLE, isExpensive = true)
    private val scope = BlockScope("Enemy", customBlocks = listOf(sees.signature), eventType = EventType.EVERY_FRAME)
    private val ifSees = BlockDefinition.If(ConditionDefinition.Result("game.sees"))

    @Test
    fun anExpensiveConditionShowsHowOftenItIsCheckedAndTakesAnotherTime() = uiTest(width = 700, height = 200) {
        val changes = mutableListOf<BlockDefinition>()
        showing { IfParameters(ifSees, scope) { changes += it } }
        onNodeWithText("Checked every").assertIsDisplayed()
        saveSnapshot("if-checked-every")
        onNodeWithText("0.25").performTextReplacement("1")
        waitForIdle()
        assertEquals<List<BlockDefinition>>(listOf(ifSees.copy(checkedEvery = NumberValue.Fixed(1f))), changes)
    }

    @Test
    fun theTimeIsNeverAnEdge() = uiTest(width = 700, height = 500) {
        showing { IfParameters(ifSees, scope) {} }
        onNodeWithContentDescription("Kind of number").performClick()
        onNodeWithText("An edge of the Scene").assertDoesNotExist()
        saveSnapshot("if-checked-every-kinds")
    }

    @Test
    fun aConditionCheckedEachTimeShowsNoTime() = uiTest(width = 700, height = 200) {
        showing { IfParameters(BlockDefinition.If(), scope) {} }
        onNodeWithText("Checked every").assertDoesNotExist()
    }

    @Test
    fun anIfBlockEveryFrameCanRunOnlyAsItsConditionBecomesTrue() = uiTest(width = 700, height = 200) {
        val changes = mutableListOf<BlockDefinition>()
        showing { IfParameters(BlockDefinition.If(), scope) { changes += it } }
        saveSnapshot("if-when-becomes-true")
        onNodeWithText("Only as it becomes true").performClick()
        waitForIdle()
        assertEquals<List<BlockDefinition>>(listOf(BlockDefinition.If(whenBecomesTrue = true)), changes)
    }

    @Test
    fun whereNothingIsWatchedOnlyAnIfBlockSetToItOffersTurningItOff() = uiTest(width = 700, height = 200) {
        val keyPressed = scope.copy(eventType = EventType.KEY_PRESSED)
        var block by mutableStateOf(BlockDefinition.If())
        showing { IfParameters(block, keyPressed) {} }
        onNodeWithText("Only as it becomes true").assertDoesNotExist()
        block = BlockDefinition.If(whenBecomesTrue = true)
        onNodeWithText("Only as it becomes true").assertIsDisplayed()
    }
}
