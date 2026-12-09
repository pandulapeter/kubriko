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

import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DetailsColumnTest {
    private val ball = ActorTypeDefinition(name = "Ball", properties = listOf(PropertyDefinition.Number("speed")))

    @Test
    fun anActorTypesPropertiesFollowItsAppearance() = uiTest(width = 300, height = 1400) {
        showing {
            DetailsColumn(
                modifier = Modifier,
                definition = ball,
                scope = BlockScope.of(ball, listOf(ball)),
                sprites = SpriteChoices(),
                fonts = emptyList(),
                propertyKeys = listOf(1L),
                inheritance = Inheritance(),
                actions = BlockTypeEditorActions(ball, onCommand = { _, _ -> }, onCommandIfValid = { null }),
                highlight = null,
                shownEvent = ShownEvent(null) {},
            )
        }
        val properties = onNodeWithText("Properties").getBoundsInRoot()
        val movement = onNodeWithText("Movement").getBoundsInRoot()
        assertTrue(properties.top < movement.top)
        saveSnapshot("details-column")
    }
}
