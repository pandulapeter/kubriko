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

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.SavingBlock
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class SavedChoiceTest {

    @Test
    fun aManagerTypeIsSavedWhenTheUserSaysSoAndAStorylineAlways() = uiTest(width = 360, height = 240) {
        var definition by mutableStateOf(ManagerTypeDefinition("Shop"))
        showing {
            Column {
                SavedChoice(definition, onChange = { definition = definition.copy(isSaved = it) })
                SavedChoice(ManagerTypeDefinition("Story", events = listOf(EventDefinition(EventType.BEAT, name = "Opening"))), onChange = { error("A storyline is always saved.") })
            }
        }
        onNodeWithText("Saved games keep its Properties").assertIsOff().performClick()
        waitForIdle()
        onNodeWithText("Saved games keep its Properties").assertIsOn()
        onNodeWithText("Saved games keep where this story is, and its Properties.").assertHasNoClickAction()
        saveSnapshot("saved-choice")
    }

    @Test
    fun theBlocksThatSaveAndLoadSayWhatIsKeptAndWhen() = uiTest(width = 1200, height = 700) {
        val edited = EditedType(ManagerTypeDefinition("Menu", events = listOf(EventDefinition(EventType.GAME_STARTED, blocks = listOf(SavingBlock.SaveGame, SavingBlock.LoadGame)))))
        showing { edited.Editor() }
        onNodeWithText("Other Actors, Timers, and routines aren't kept.", substring = true).assertExists()
        onNodeWithText("A game with this Block also saves by itself whenever a beat is over.", substring = true).assertExists()
        saveSnapshot("saving-notes")
    }
}
