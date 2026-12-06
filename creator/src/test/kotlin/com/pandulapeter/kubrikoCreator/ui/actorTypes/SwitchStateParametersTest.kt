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
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextReplacement
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SwitchStateParametersTest {
    private val scope = BlockScope("Dog", stateNames = listOf("idle", "running"), eventType = EventType.DECIDE_STATE)
    private val switch = BlockDefinition.SwitchState("running")

    @Test
    fun aRuleTakesHowLongTheRulesKeepItsState() = uiTest(width = 700, height = 200) {
        val changes = mutableListOf<BlockDefinition>()
        showing { SwitchStateParameters(switch, scope) { changes += it } }
        onNodeWithText("for at least").assertIsDisplayed()
        saveSnapshot("switch-state-minimum-time")
        onNodeWithText("0").performTextReplacement("2")
        waitForIdle()
        assertEquals<List<BlockDefinition>>(listOf(switch.copy(minimumSeconds = NumberValue.Fixed(2f))), changes)
    }

    @Test
    fun noTimeIsLeftOut() = uiTest(width = 700, height = 200) {
        val changes = mutableListOf<BlockDefinition>()
        showing { SwitchStateParameters(switch.copy(minimumSeconds = NumberValue.Fixed(2f)), scope) { changes += it } }
        onNodeWithText("2").performTextReplacement("0")
        waitForIdle()
        onNodeWithText("0").performTextReplacement("-0")
        waitForIdle()
        assertEquals<List<BlockDefinition>>(listOf(switch, switch), changes)
    }

    @Test
    fun aSwitchOutsideTheRulesTakesNoTime() = uiTest(width = 700, height = 200) {
        showing { SwitchStateParameters(switch, scope.copy(eventType = EventType.EVERY_FRAME)) {} }
        onNodeWithText("for at least").assertDoesNotExist()
    }
}
