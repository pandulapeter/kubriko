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
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class RuleGroupUiTest {

    @Test
    fun theGroupIsSetOnceTypedAndEmptiedForNone() = uiTest(width = 420, height = 200) {
        val changes = mutableListOf<String?>()
        showing {
            RuleGroupSection(EventDefinition(EventType.DECIDE_STATE, group = "danger"), onGroupChange = { changes += it; null })
        }
        onNodeWithText("Run the parent's Event among them", substring = true).assertExists()
        saveSnapshot("rule-group-section")
        onNode(hasSetTextAction()).performTextClearance()
        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
        onNode(hasSetTextAction()).performTextInput("calm")
        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
        assertEquals(listOf(null, "calm"), changes)
    }

    @Test
    fun aRefusedGroupSaysWhy() = uiTest(width = 420, height = 220) {
        showing {
            RuleGroupSection(EventDefinition(EventType.DECIDE_STATE), onGroupChange = { Rejection(NameProblem.RULE_GROUP_FIRST_CHARACTER) })
        }
        onNode(hasSetTextAction()).performTextInput("calm")
        onNode(hasSetTextAction()).performKeyInput { pressKey(Key.Enter) }
        onNodeWithText("A group of rules is named starting with a lowercase letter", substring = true).assertExists()
    }

    @Test
    fun aGroupIsTypedEmptyOrAsANameAFunctionCanTake() {
        assertTrue(isRuleGroupTyped(""))
        assertTrue(isRuleGroupTyped("danger2"))
        assertFalse(isRuleGroupTyped("Danger"))
        assertFalse(isRuleGroupTyped("calm down"))
    }
}
