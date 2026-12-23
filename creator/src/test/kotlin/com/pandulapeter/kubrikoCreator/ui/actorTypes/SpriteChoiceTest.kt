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

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.kubrikoCreator.actors.ActorAppearance
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.LocalNewActorSprites
import com.pandulapeter.kubrikoCreator.ui.NewActorSprites
import com.pandulapeter.kubrikoCreator.ui.theme.ThemeChoice
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SpriteChoiceTest {

    @Test
    fun aTypeOfAProjectWithoutSpritesGetsItsFirstOneHere() = ThemeChoice.entries.filter { it != ThemeChoice.SYSTEM }.forEach { theme ->
        val asked = mutableListOf<String>()
        uiTest(width = 270, height = 420) {
            val newSprites = NewActorSprites(
                onDraw = { actorType, name, width, height -> null.also { asked += "$actorType: $name $width x $height" } },
                onAdd = { asked += "$it: file" },
            )
            showing(theme) {
                CompositionLocalProvider(LocalNewActorSprites provides newSprites) {
                    AppearanceColumn(ActorTypeDefinition("Ball"), ActorAppearance(), SpriteChoices(), onChange = {}, onSheetChange = { _, _, _ -> })
                }
            }
            saveSnapshot("sprite-choice-first-${theme.name.lowercase()}")
            onNodeWithText("Add an image…").performClick()
            onNodeWithText("Draw one…").performClick()
            waitForIdle()
            onNode(hasSetTextAction() and isFocused()).performTextInput("ball")
            onAllNodesWithText("Create").onFirst().performClick()
            waitForIdle()
        }
        assertEquals(listOf("Ball: file", "Ball: ball 32 x 32"), asked)
    }
}
