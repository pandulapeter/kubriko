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

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.AskedAndRefused
import com.pandulapeter.kubrikoCreator.commands.ChangeRecord
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveProperty
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class DetailsColumnTest {
    private val ball = ActorTypeDefinition(name = "Ball", properties = listOf(PropertyDefinition.Number("speed")))

    @Composable
    private fun Details(refusedEdits: RefusedEdits = RefusedEdits()) = DetailsColumn(
        modifier = Modifier,
        definition = ball,
        scope = BlockScope.of(ball, listOf(ball)),
        sprites = SpriteChoices(),
        fonts = emptyList(),
        propertyKeys = listOf(1L),
        inheritance = Inheritance(),
        actions = BlockTypeEditorActions(ball, onCommand = { _, _ -> }, onCommandIfValid = { null }, refusedEdits),
        highlight = null,
        shownEvent = ShownEvent(null) {},
    )

    @Test
    fun anActorTypesPropertiesFollowItsAppearance() = uiTest(width = 300, height = 1400) {
        showing { Details() }
        val properties = onNodeWithText("Properties").getBoundsInRoot()
        val movement = onNodeWithText("Movement").getBoundsInRoot()
        assertTrue(properties.top < movement.top)
        saveSnapshot("details-column")
    }

    @Test
    fun whatWasTypedIntoAPropertyThatIsGoneStaysAboveThem() = uiTest(width = 300, height = 700) {
        val undo = ChangeRecord(revision = 2, commandName = RemoveProperty.name, target = null, step = ChangeRecord.Step.UNDO)
        val refused = AskedAndRefused(EditProperty.name, Rejection(CommandProblem.CHANGED_MEANWHILE, "Ball"), changedBy = undo)
        val edits = RefusedEdits().apply { add(RefusedEdit(EditorArea.DETAILS, ball, refused, EditedThing.Named("hp"), typed = "125")) }
        showing { Details(edits) }
        onNodeWithText("\"Edit Property\" wasn't done to \"hp\" in Ball. An undo or a redo changed or removed it first.").assertExists()
        assertTrue(onNodeWithText("What you typed: 125").getBoundsInRoot().bottom <= onNodeWithText("Appearance").getBoundsInRoot().top)
        saveSnapshot("details-column-refused-edit")
    }
}
