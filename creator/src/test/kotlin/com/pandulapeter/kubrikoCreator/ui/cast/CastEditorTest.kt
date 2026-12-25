/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.cast

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.text.TextRange
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.cast.CreateCastMember
import com.pandulapeter.kubrikoCreator.commands.cast.DeleteCastMember
import com.pandulapeter.kubrikoCreator.commands.cast.RenameCastMember
import com.pandulapeter.kubrikoCreator.commands.cast.SetCastMemberDetails
import com.pandulapeter.kubrikoCreator.commands.cast.SetCastMemberValue
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.LocalUsageFinder
import com.pandulapeter.kubrikoCreator.ui.ProjectVocabulary
import com.pandulapeter.kubrikoCreator.ui.actorTypes.SpriteChoices
import com.pandulapeter.kubrikoCreator.ui.components.PanelLayout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalTestApi::class)
class CastEditorTest {
    private val villager = ActorTypeDefinition("Villager", properties = listOf(PropertyDefinition.Number("coins", 1f), PropertyDefinition.Text("trade", "none"), PropertyDefinition.Toggle("isAwake")))
    private val person = ActorTypeDefinition("Person", isOnlyParent = true)
    private val smith = CastMemberDefinition("Smith", "Villager", title = "The old smith", description = "Shoes the horses", values = listOf(PropertyDefinition.Number("coins", 9f)))

    private var cast by mutableStateOf(listOf(smith, CastMemberDefinition("Baker", "Villager")))
    private var types by mutableStateOf(listOf(villager, person))
    private val commands = mutableListOf<Invocation<*>>()
    private val commandsWithoutReport = mutableListOf<Invocation<*>>()
    private val opened = mutableListOf<String>()
    private val usagesAskedFor = mutableListOf<RelationSubject>()

    private fun showingEditor(checks: ComposeUiTest.() -> Unit) = uiTest(width = 1000, height = 600) {
        showing {
            CompositionLocalProvider(LocalUsageFinder provides { usagesAskedFor += it }) {
                CastEditor(
                    vocabulary = ProjectVocabulary(cast = cast),
                    types = types,
                    sprites = SpriteChoices(),
                    audioFiles = null,
                    sceneNames = emptyList(),
                    onCommand = { invocation, onSuccess ->
                        commands += invocation
                        (invocation.input as? CreateCastMember.Input)?.let { cast = cast + CastMemberDefinition(it.name, it.actorType) }
                        onSuccess()
                    },
                    onCommandIfValid = { invocation ->
                        commandsWithoutReport += invocation
                        null
                    },
                    panelLayout = PanelLayout(emptyMap(), onSizeChange = { _, _ -> }, onSizeReset = {}),
                    onTypeSelected = { opened += it },
                )
            }
        }
        waitForIdle()
        checks()
    }

    @Test
    fun itListsTheCastAndShowsTheOneChosen() = showingEditor {
        onNodeWithText("Smith").performClick()
        waitForIdle()
        saveSnapshot("cast-editor")
        onNodeWithText("The old smith").performTextReplacement("The young smith")
        waitForIdle()
        assertEquals(listOf<Any?>(SetCastMemberDetails.Input("Smith", title = "The young smith")), commands.map { it.input })
        onNodeWithContentDescription("Open the Actor type").performClick()
        assertEquals(listOf("Villager"), opened)
    }

    @Test
    fun onlyAValueOfItsOwnGoesBackToTheTypes() = showingEditor {
        onNodeWithContentDescription("Use the type's value").assertDoesNotExist()
        onNodeWithText("Smith").performClick()
        waitForIdle()
        onNodeWithContentDescription("Use the type's value").performClick()
        onNode(hasSetTextAction() and hasText("none")).performTextReplacement("iron")
        waitForIdle()
        assertEquals(
            listOf<Any?>(SetCastMemberValue.Input("Smith", "coins"), SetCastMemberValue.Input("Smith", "trade", PropertyDefinition.Text("trade", "iron"))),
            commands.map { (it.input as SetCastMemberValue.Input).copy(isTyped = true) },
        )
        assertEquals(emptyList(), commandsWithoutReport, "a refused value is said")
    }

    @Test
    fun aNewMemberIsOfATypeThatHasActors() = showingEditor {
        onNodeWithContentDescription("New member of the cast").performClick()
        waitForIdle()
        saveSnapshot("cast-new-member")
        onNodeWithText("Person").assertDoesNotExist()
        // The list's own, over the type of the member shown behind it.
        onAllNodesWithText("Villager").onLast().performClick()
        waitForIdle()
        assertEquals(listOf<Any?>(CreateCastMember.Input("NewMember", "Villager")), commands.map { it.input })
        val name = onNode(hasSetTextAction() and isFocused()).assert(hasText("NewMember"))
        assertEquals(TextRange(0, 9), name.fetchSemanticsNode().config[SemanticsProperties.TextSelectionRange])
        saveSnapshot("cast-new-member-named")
        name.performTextReplacement("Innkeeper")
        onNode(hasSetTextAction() and isFocused()).performKeyInput { pressKey(Key.Enter) }
        assertEquals(listOf<Any?>(RenameCastMember.Input("NewMember", "Innkeeper")), commandsWithoutReport.map { it.input })
    }

    @Test
    fun theMenuOfARowFindsTheUsagesOfItsMemberAndDeletesIt() = showingEditor {
        fun choose(action: String) {
            onNodeWithText("Smith").performMouseInput { rightClick() }
            waitForIdle()
            onNodeWithText(action).performClick()
            waitForIdle()
        }
        choose("Find usages")
        choose("Delete from the cast")
        assertEquals(listOf<RelationSubject>(RelationSubject.CastMember("Smith")), usagesAskedFor)
        assertEquals(listOf<Any?>(DeleteCastMember.Input("Smith")), commands.map { it.input })
    }

    @Test
    fun anEmptyCastSaysWhatOneIsForAndAGameWithoutTypesWhatToMakeFirst() {
        cast = emptyList()
        types = emptyList()
        showingEditor {
            onNodeWithText("No cast yet.", substring = true).assertExists()
            saveSnapshot("cast-empty")
            onNodeWithContentDescription("New member of the cast").performClick()
            waitForIdle()
            onAllNodesWithText("Make an Actor type first, for the member to be of.").assertCountEquals(1)
        }
    }

    @Test
    fun theShownOneIsTheSelectedWhileItExistsOtherwiseTheFirstByName() {
        assertEquals("Smith", shownCastMember(cast, "Smith")?.name)
        assertEquals("Baker", shownCastMember(cast, "Gone")?.name)
        assertNull(shownCastMember(emptyList(), "Smith"))
    }
}
