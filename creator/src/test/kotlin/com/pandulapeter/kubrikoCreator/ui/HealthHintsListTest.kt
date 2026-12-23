/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertHasNoClickAction
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.withKeyDown
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.context.RelationPlace
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The line of an editor that counts what is wrong or worth a look, and the list it opens.
 */
@OptIn(ExperimentalTestApi::class)
class HealthHintsListTest {
    private val ball = ActorTypeDefinition(
        name = "Ball",
        events = listOf(EventDefinition(EventType.COLLISION, otherActorType = "Brick", blocks = listOf(BlockDefinition.RemoveSelf, BlockDefinition.SetVelocity()))),
    )
    private val unused = HealthFinding(HealthFinding.Kind.UNUSED_ACTOR_TYPE, RelationSubject.Type("Ball"))
    private val absent = HealthFinding(HealthFinding.Kind.COLLISION_WITH_ABSENT_TYPE, RelationSubject.Type("Ball"), "Brick", place = RelationPlace.Type("Ball", 0))
    private val missing = HealthFinding(HealthFinding.Kind.REFERENCE_MISSING, RelationSubject.Type("Ball"), "Ball#0.1", "Ghost", RelationPlace.Type("Ball", 0, 1))

    private fun ComposeUiTest.showingLine(findings: List<HealthFinding>, onOpen: (HealthFinding) -> Unit = {}) {
        val types = PlaceTypes { listOf(ball) }
        showing {
            CompositionLocalProvider(LocalPlaceTypes provides types) {
                HealthHintsLine(findings.summary(), onOpen)
            }
        }
    }

    @Test
    fun problemsAreCountedAndListedBeforeHints() {
        val summary = listOf(unused, missing, absent).summary()
        assertEquals(listOf(missing), summary.problems)
        assertEquals(listOf(unused, absent), summary.hints)
        assertEquals(true, emptyList<HealthFinding>().summary().isEmpty)
    }

    @Test
    fun theLineComesAndGoesWithTheFindingsOfItsPlace() = uiTest(width = 360, height = 80) {
        var hints by mutableStateOf(healthHintsOf(listOf(unused), emptyMap()))
        showing {
            CompositionLocalProvider(LocalHealthHints provides hints) {
                HealthHintsList(place = HealthFindingPlace.Type("Ball"))
            }
        }
        onNodeWithText("1 hint").assertExists()
        hints = healthHintsOf(listOf(HealthFinding(HealthFinding.Kind.UNUSED_ACTOR_TYPE, RelationSubject.Type("Brick"))), emptyMap())
        onNodeWithText("1 hint").assertDoesNotExist()
    }

    @Test
    fun theLineOpensAListWhoseRowsLeadToTheirEventOrBlock() = uiTest(width = 520, height = 320) {
        val opened = mutableListOf<HealthFinding>()
        showingLine(listOf(unused, absent, missing)) { opened += it }
        onNodeWithText("1 problem").assertExists()
        onNodeWithText("Names Ghost, which no longer exists.").assertDoesNotExist()
        onNodeWithText("2 hints").performClick()
        onNodeWithText("When it collides with: Brick").assertExists()
        onNodeWithText("No Scene places it, and no Block adds it.").assertHasNoClickAction()
        saveSnapshot("health-hints-popover")
        onNodeWithText("When it collides with: Brick › Set velocity").assertHasClickAction().performClick()
        assertEquals(listOf(missing), opened)
        onNodeWithText("Names Ghost, which no longer exists.").assertDoesNotExist()
    }

    @Test
    fun aHintAboutAPropertyLeadsToIt() = uiTest(width = 520, height = 320) {
        val opened = mutableListOf<HealthFinding>()
        val unread = HealthFinding(HealthFinding.Kind.UNREAD_PROPERTY, RelationSubject.Property("Ball", "lives"))
        showingLine(listOf(unread)) { opened += it }
        onNodeWithText("1 hint").performClick()
        onNodeWithText("Nothing reads the Property lives.").assertHasClickAction().performClick()
        assertEquals(listOf(unread), opened)
    }

    @Test
    fun theKeysGoThroughTheListOpenARowAndCloseIt() = uiTest(width = 520, height = 320) {
        val opened = mutableListOf<HealthFinding>()
        fun press(key: Key) = onList().performKeyInput { pressKey(key) }
        showingLine(listOf(missing, unused, absent)) { opened += it }
        onNodeWithText("1 problem").performClick()
        onNode(hasText("Problem") and hasText("Names Ghost, which no longer exists.")).assertIsSelected()
        press(Key.DirectionDown)
        onNode(hasText("Hint") and hasText("No Scene places it, and no Block adds it.")).assertIsSelected()
        press(Key.MoveEnd)
        press(Key.Enter)
        assertEquals(listOf(absent), opened)
        onNodeWithText("Names Ghost, which no longer exists.").assertDoesNotExist()
        onNodeWithText("1 problem").performClick()
        press(Key.Escape)
        onNodeWithText("Names Ghost, which no longer exists.").assertDoesNotExist()
        assertEquals(1, opened.size)
    }

    @Test
    fun enterOnARowWithNowhereToGoOpensItsMenu() = uiTest(width = 520, height = 320) {
        val opened = mutableListOf<HealthFinding>()
        showingLine(listOf(missing, unused)) { opened += it }
        onNodeWithText("1 problem").performClick()
        onList().performKeyInput { pressKey(Key.DirectionDown) }
        onList().performKeyInput { pressKey(Key.Enter) }
        onNodeWithText("Copy").assertIsFocused()
        assertEquals(emptyList(), opened, "The whole type is open already.")
    }

    @Test
    fun theMenuKeyOpensTheMenuOfTheRowTheKeysAreAt() = uiTest(width = 520, height = 320) {
        val opened = mutableListOf<HealthFinding>()
        showingLine(listOf(missing, unused)) { opened += it }
        onNodeWithText("1 problem").performClick()
        onList().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.F10) } }
        onNodeWithText("Copy").assertIsFocused()
        assertEquals(emptyList(), opened)
    }

    @Test
    fun tabStopsAtNoRowNorItsButton() = uiTest(width = 520, height = 320) {
        showingLine(listOf(missing, absent))
        onNodeWithText("1 problem").performClick()
        repeat(4) {
            onAllNodes(isRoot()).onLast().performKeyInput { pressKey(Key.Tab) }
            onNode(isFocused() and hasContentDescription("More options")).assertDoesNotExist()
        }
    }

    /**
     * The open list, as long as it has the focus itself.
     */
    private fun ComposeUiTest.onList() = onNode(isFocused() and hasAnyDescendant(hasText("Names Ghost, which no longer exists.")))

    @Test
    fun aRowsMenuAsksTheAssistantInWordsUnlessItIsBusy() = uiTest(width = 520, height = 320) {
        val prompts = mutableListOf<String>()
        var isBusy by mutableStateOf(true)
        showing {
            CompositionLocalProvider(LocalDescriptionWriter provides DescriptionWriter(isBusy) { prompts += it }) {
                HealthHintsLine(listOf(missing).summary(), onOpen = {})
            }
        }
        onNodeWithText("1 problem").performClick()
        onNodeWithText("Names Ghost, which no longer exists.").performMouseInput { rightClick() }
        onNodeWithText("Copy").assertExists()
        onNodeWithText("Ask the assistant about this").assertIsNotEnabled()
        isBusy = false
        onNodeWithText("Ask the assistant about this").performClick()
        assertEquals(listOf("In Ball: Names Ghost, which no longer exists. What should I do about it?"), prompts)
        onNodeWithText("Names Ghost, which no longer exists.").assertDoesNotExist()
    }

    @Test
    fun aListOfManyScrolls() = uiTest(width = 520, height = 420) {
        val names = (1..30).map { "AnActorTypeWithAnExceptionallyLongNameThatHasToWrapSomewhere$it" }
        showingLine(names.map { HealthFinding(HealthFinding.Kind.COLLISION_WITH_ABSENT_TYPE, RelationSubject.Type("Ball"), it, place = RelationPlace.Type("Ball", 0)) })
        onNodeWithText("30 hints").performClick()
        onNodeWithText(names.last(), substring = true).assertDoesNotExist()
        onNode(isFocused() and hasAnyDescendant(hasText(names.first(), substring = true))).performKeyInput { pressKey(Key.MoveEnd) }
        onNodeWithText(names.last(), substring = true).assertExists()
        saveSnapshot("health-hints-popover-long")
    }

    @Test
    fun aNarrowLineKeepsItsNumbers() = uiTest(width = 360, height = 60) {
        showing { HealthHintsLine(listOf(missing, unused, absent).summary(), onOpen = {}, modifier = Modifier.width(120.dp)) }
        onNode(hasContentDescription("1 problem") and hasContentDescription("2 hints")).assertHasClickAction()
        onNodeWithText("2 hints").assertDoesNotExist()
        saveSnapshot("health-hints-line-narrow")
    }
}
