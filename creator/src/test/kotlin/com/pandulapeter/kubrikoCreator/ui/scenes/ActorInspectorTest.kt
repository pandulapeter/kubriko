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
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performTextReplacement
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.actor.body.PointBody
import com.pandulapeter.kubrikoCreator.actors.ActorAppearance
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.scenes.SetActorValues
import com.pandulapeter.kubrikoCreator.sceneRuntime.ActorBodyValues
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class ActorInspectorTest {
    private val changes = mutableListOf<SetActorValues.Input>()

    private fun inspecting(state: String, definition: ActorTypeDefinition?, isMarker: Boolean = false, member: CastMemberDefinition? = null, checks: ComposeUiTest.() -> Unit) = uiTest(width = 280, height = 500) {
        showing {
            ActorInspector(
                body = ActorBodyValues.of(if (isMarker) PointBody() else BoxBody()),
                state = state,
                definition = definition,
                isMarker = isMarker,
                member = member,
                appearance = ActorAppearance(),
                onChange = { changes += SetActorValues.Input("main", "a1").it() },
                onStateValueChange = { _, _, _ -> },
            )
        }
        checks()
    }

    @Test
    fun aBlockBuiltActorsNameIsShownAndChanged() = inspecting("""{"actorName":"Gate"}""", ActorTypeDefinition("Door")) {
        saveSnapshot("actor-inspector-name")
        onNodeWithText("Gate").performTextReplacement("Exit")
        waitForIdle()
        assertEquals(listOf(SetActorValues.Input("main", "a1", name = "Exit")), changes)
    }

    @Test
    fun anUnnamedOneSaysWhatItsNameIsFor() = inspecting("{}", ActorTypeDefinition("Door")) {
        onNodeWithText("For Blocks to find it by", substring = true).assertExists()
    }

    @Test
    fun aMarkerHasOnlyItsNameAndPosition() = inspecting("""{"body":{"position":{"x":0,"y":0}},"actorName":"exit"}""", definition = null, isMarker = true) {
        saveSnapshot("actor-inspector-marker")
        onNodeWithText("actorName").assertDoesNotExist()
        onNodeWithText("Width").assertDoesNotExist()
        onNodeWithText("exit").performTextReplacement("door")
        waitForIdle()
        assertEquals(listOf(SetActorValues.Input("main", "a1", name = "door")), changes)
    }

    @Test
    fun aHandWrittenOneHasNoNameField() = inspecting("{}", definition = null) {
        onNodeWithText("For Blocks to find it by", substring = true).assertDoesNotExist()
    }

    @Test
    fun aMembersOwnValuesAreLeftToTheCast() {
        val villager = ActorTypeDefinition("Villager", properties = listOf(PropertyDefinition.Number("coins", 1f), PropertyDefinition.Text("trade", "none")))
        val smith = CastMemberDefinition("Smith", "Villager", values = listOf(PropertyDefinition.Number("coins", 9f)))
        inspecting("""{"castMember":"Smith"}""", villager, member = smith) {
            saveSnapshot("actor-inspector-cast-member")
            onNodeWithText("trade").assertExists()
            onNodeWithText("coins").assertDoesNotExist()
            onNodeWithText("changed in the cast: coins", substring = true).assertExists()
        }
    }
}
