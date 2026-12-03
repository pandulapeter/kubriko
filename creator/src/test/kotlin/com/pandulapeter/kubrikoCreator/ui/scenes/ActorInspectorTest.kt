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
import com.pandulapeter.kubrikoCreator.actors.ActorAppearance
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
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

    private fun inspecting(state: String, definition: ActorTypeDefinition?, checks: ComposeUiTest.() -> Unit) = uiTest(width = 280, height = 500) {
        showing {
            ActorInspector(
                body = ActorBodyValues.of(BoxBody()),
                state = state,
                definition = definition,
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
    fun aHandWrittenOneHasNoNameField() = inspecting("{}", definition = null) {
        onNodeWithText("For Blocks to find it by", substring = true).assertDoesNotExist()
    }
}
