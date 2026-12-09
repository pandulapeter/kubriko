/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.customEvents

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test

@OptIn(ExperimentalTestApi::class)
class CustomEventDetailsTest {

    private val playerDied = CustomEventDefinition(
        name = "PlayerDied",
        parameters = listOf(PropertyDefinition.Number("lives"), PropertyDefinition.Number("score")),
    )

    @Test
    fun aParameterBeingEditedKeepsItsFieldWhenOneAboveItIsRemoved() = uiTest(width = 520, height = 500) {
        var shown by mutableStateOf(playerDied)
        showing {
            CustomEventDetails(
                customEvent = shown,
                otherNames = emptyList(),
                use = CustomEventUse(emptyList(), emptyList()),
                onCommand = { _, _ -> },
                onCommandIfValid = { null },
                onRenamed = {},
            )
        }
        val score = hasSetTextAction() and hasText("score")
        onNode(score).performClick()
        shown = playerDied.copy(parameters = listOf(PropertyDefinition.Number("score")))
        waitForIdle()
        onNode(score).assertIsFocused()
    }
}
