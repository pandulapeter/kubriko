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
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.GamepadButtonChoice
import com.pandulapeter.kubrikoCreator.actors.Interactor
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetInteracts
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class InteractsColumnTest {

    @Test
    fun interactingIsSwitchedOnWithItsKeyShown() = uiTest {
        var definition by mutableStateOf(ActorTypeDefinition(name = "Player"))
        val changes = mutableListOf<SetInteracts.Input>()
        showing {
            InteractsColumn(
                definition = definition,
                family = ActorTypeFamily(listOf(definition)),
                onChange = { changes += it },
            )
        }
        onNodeWithText("Interacts with what other Actors offer, as a player does. A game has one Actor type that does.").assertExists()
        onNode(isToggleable() and hasText("Interacts")).performClick()
        assertEquals(listOf(SetInteracts.Input("Player", interacts = true)), changes)
        definition = definition.copy(interacts = Interactor())
        waitForIdle()
        onNodeWithText("E").assertExists()
        onNodeWithText("No gamepad button").performClick()
        onNodeWithText("Bottom face button (A, Cross)").performClick()
        assertEquals(SetInteracts.Input("Player", button = GamepadButtonChoice.SOUTH), changes.last())
        onNodeWithText("Offered the nearest Actor offering an interaction within reach, and interacts with it by its key.").assertExists()
        saveSnapshot("interacts-on")
    }

    @Test
    fun anotherTypeInteractingTakesTheSwitchAwayAndAChildInheritsIt() = uiTest {
        val player = ActorTypeDefinition(name = "Player", interacts = Interactor())
        val hero = ActorTypeDefinition(name = "Hero", parent = "Player")
        val door = ActorTypeDefinition(name = "Door")
        val family = ActorTypeFamily(listOf(player, hero, door))
        var shown by mutableStateOf(door)
        showing { InteractsColumn(definition = shown, family = family, onChange = {}) }
        onNode(isToggleable() and hasText("Interacts")).assertIsNotEnabled()
        onNodeWithText("Player is the Actor type that interacts, and a game has one.").assertExists()
        shown = hero
        waitForIdle()
        onNode(isToggleable() and hasText("Interacts")).assertIsOn().assertIsNotEnabled()
        onNodeWithText("Interacts, as Player does.").assertExists()
        saveSnapshot("interacts-inherited")
    }
}
