/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.scenes

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.scenes.ActorValueChanges
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.components.TypedEdits
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ActorsInspectorTest {
    private val changes = mutableListOf<Pair<ActorValueChanges, Boolean>>()

    private fun inspecting(values: SharedActorValues, checks: ComposeUiTest.() -> Unit) = uiTest(width = 280, height = 640) {
        showing { ActorsInspector(values = values, onChange = { changes += ActorValueChanges("a").it() to TypedEdits.isTyping }) }
        checks()
    }

    @Test
    fun whatDiffersSaysSoAndIsSetForAllWhileWhatAgreesShows() = inspecting(
        SharedActorValues(
            position = SharedActorValues.Position(SharedValue(5f), SharedValue(null)),
            box = SharedActorValues.Box(SharedValue(null), SharedValue(20f), SharedValue(null), SharedValue(1f), SharedValue(1f)),
            color = SharedValue(null),
            properties = listOf(
                SharedActorValues.Property(PropertyDefinition.Text("label", "gate"), isMixed = true),
                SharedActorValues.Property(PropertyDefinition.Toggle("isOpen", true), isMixed = true),
                SharedActorValues.Property(PropertyDefinition.ActorType("target", "Ball"), isMixed = true),
                SharedActorValues.Property(PropertyDefinition.Sound("knock", "files/knock.wav"), isMixed = true),
                SharedActorValues.Property(PropertyDefinition.NumberList("route", listOf(1f)), isMixed = true),
                SharedActorValues.Property(PropertyDefinition.Number("hits", 3f), isMixed = false),
            ),
        ),
    ) {
        saveSnapshot("actors-inspector-mixed")
        onNodeWithText("gate").assertDoesNotExist()
        onNodeWithText("Ball").assertDoesNotExist()
        onNodeWithText("20").assertExists()
        onNodeWithText("3").assertExists()
        onNodeWithText("isOpen (mixed)").performClick()
        onNode(hasSetTextAction() and hasText("Rotation (degrees)", substring = true)).performTextReplacement("90")
        waitForIdle()
        assertEquals(
            listOf(
                ActorValueChanges("a", properties = listOf(ActorValueChanges.PropertyValue("isOpen", toggle = true))) to false,
                ActorValueChanges("a", rotation = 90f) to true,
            ),
            changes,
        )
    }

    @Test
    fun whatNotEveryActorHasIsLeftOut() = inspecting(SharedActorValues(SharedActorValues.Position(SharedValue(5f), SharedValue(6f)), box = null, color = null, properties = emptyList())) {
        onNodeWithText("Width").assertDoesNotExist()
        onNodeWithText("Color").assertDoesNotExist()
        onAllNodesWithText("Mixed").fetchSemanticsNodes().size.let { assertEquals(0, it) }
    }
}
