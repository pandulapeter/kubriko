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

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.withKeyDown
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.store.BlockClipboard
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.actorTypes.InsertEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveEvent
import com.pandulapeter.kubrikoCreator.commands.gatedChange
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.shortcutKey
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The Events of a type worked on with the keys and their menus, in the editor and through the real commands.
 */
@OptIn(ExperimentalTestApi::class)
class EventListKeyboardTest {
    private val alpha = timer("alpha")
    private val beta = timer("beta")
    private val gamma = timer("gamma")

    private fun timer(name: String) = EventDefinition(EventType.TIMER_FINISHED, timer = name, blocks = listOf(BlockDefinition.Log("in $name")), locals = listOf(PropertyDefinition.Number("steps")))

    private fun editing(vararg events: EventDefinition, checks: ComposeUiTest.(EditedType) -> Unit) = uiTest(width = 1280, height = 700) {
        val edited = EditedType(ActorTypeDefinition("Ball", events = events.toList()))
        showing { edited.Editor() }
        checks(edited)
    }

    private val EditedType.events get() = current.events

    private fun ComposeUiTest.press(key: Key, modifier: Key? = null) {
        onAllNodes(isRoot()).onFirst().performKeyInput { if (modifier == null) pressKey(key) else withKeyDown(modifier) { pressKey(key) } }
        waitForIdle()
    }

    private fun ComposeUiTest.eventRow(timer: String) = onAllNodesWithText(timer).onFirst()

    @Test
    fun theKeysShowEachEventsBlocks() = editing(alpha, beta, gamma) { edited ->
        eventRow("alpha").performClick()
        press(Key.DirectionDown)
        onNodeWithText("in beta").assertExists()
        press(Key.MoveEnd)
        onNodeWithText("in gamma").assertExists()
        saveSnapshot("event-list-walked")
        press(Key.DirectionUp)
        onNodeWithText("in beta").assertExists()
        press(Key.Delete)
        assertEquals(listOf(alpha, gamma), edited.events)
        assertEquals(1, edited.undoableSteps)
    }

    @Test
    fun aCopyHasTheEventsBlocksAndIsShown() = editing(alpha, beta) { edited ->
        eventRow("alpha").performClick()
        press(Key.D, shortcutKey)
        assertEquals(listOf(alpha, alpha, beta), edited.events)
        assertEquals(1, edited.undoableSteps)
        press(Key.DirectionDown, Key.AltLeft)
        assertEquals(listOf(alpha, beta, alpha), edited.events, "the copy moves, since it is the one shown")
        edited.commands.undo()
        edited.commands.undo()
        assertEquals(listOf(alpha, beta), edited.events)
    }

    @Test
    fun aCopyAskedForBeforeAnotherChangeGoesAfterItsEvent() = editing(alpha, beta) { edited ->
        eventRow("beta").performClick()
        val gate = CompletableDeferred<Unit>()
        edited.commands.dispatch(gatedChange(gate, ActorTypeDefinition("Ball", events = listOf(gamma, alpha, beta))))
        press(Key.D, shortcutKey)
        gate.complete(Unit)
        waitForIdle()
        assertEquals(listOf(gamma, alpha, beta, beta), edited.events)
        onNodeWithText("in beta").assertExists()
    }

    @Test
    fun aRefusedCopyIsSaidInTheListAndNotWaitedForAnyLonger() = editing(alpha, beta) { edited ->
        eventRow("alpha").performClick()
        val gate = CompletableDeferred<Unit>()
        edited.commands.dispatch(gatedChange(gate, ActorTypeDefinition("Ball", events = listOf(gamma))))
        press(Key.D, shortcutKey)
        gate.complete(Unit)
        waitForIdle()
        assertEquals(listOf(gamma), edited.events)
        onNodeWithText("wasn't done in Ball. What it was about is no longer there.", substring = true).assertExists()
        edited.commands.dispatch(Invocation(InsertEvent, InsertEvent.Input("Ball", 1, alpha)))
        waitForIdle()
        onNodeWithText("in gamma").assertExists()
        onNodeWithText("in alpha").assertDoesNotExist()
    }

    @Test
    fun aCopiedEventIsPastedAfterTheOneShown() = editing(alpha, beta) { edited ->
        eventRow("alpha").performClick()
        press(Key.C, shortcutKey)
        press(Key.DirectionDown)
        press(Key.V, shortcutKey)
        assertEquals(listOf(alpha, beta, alpha), edited.events)
        onNodeWithText("in alpha").assertExists()
    }

    @Test
    fun rightLeadsToTheBlocksAndLeftBack() = editing(alpha, beta) { edited ->
        eventRow("alpha").performClick()
        press(Key.DirectionRight)
        press(Key.DirectionDown)
        press(Key.Delete)
        assertEquals(listOf(alpha.copy(blocks = emptyList()), beta), edited.events)
        press(Key.DirectionLeft)
        press(Key.Delete)
        assertEquals(listOf(beta), edited.events)
    }

    @Test
    fun aKeyInAFieldIsTheFields() = editing(alpha, beta) { edited ->
        eventRow("alpha").performClick()
        onNodeWithText("in alpha").performClick()
        press(Key.MoveEnd)
        press(Key.Backspace)
        press(Key.D, shortcutKey)
        assertEquals(listOf(alpha.copy(blocks = listOf(BlockDefinition.Log("in alph"))), beta), edited.events)
    }

    @Test
    fun anEventRemovedByAnotherIsNotFollowedByItsNeighborBeingRemoved() = editing(alpha, beta, gamma) { edited ->
        eventRow("beta").performClick()
        waitForIdle()
        edited.commands.dispatch(Invocation(RemoveEvent, RemoveEvent.Input("Ball", 1)))
        waitForIdle()
        press(Key.Delete)
        assertEquals(listOf(alpha, gamma), edited.events)
        press(Key.Delete)
        assertEquals(listOf(alpha), edited.events)
    }

    @Test
    fun anEventRemovedByAnotherBeforeItIsShownIsNotFollowedByItsNeighborBeingRemoved() = editing(alpha, beta, gamma) { edited ->
        eventRow("beta").performClick()
        edited.commands.dispatch(Invocation(RemoveEvent, RemoveEvent.Input("Ball", 1)))
        waitForIdle()
        press(Key.Delete)
        assertEquals(listOf(alpha, gamma), edited.events)
    }

    @Test
    fun theMenuOfAnotherEventIsForThatEvent() = editing(alpha, beta) { edited ->
        eventRow("beta").performMouseInput { rightClick() }
        waitForIdle()
        saveSnapshot("event-list-item-menu")
        onNodeWithText("Move up").performClick()
        waitForIdle()
        assertEquals(listOf(beta, alpha), edited.events)
    }

    @Test
    fun aPasteOfNothingThatCanBePastedSaysWhy() = editing(alpha) { edited ->
        eventRow("alpha").performClick()
        press(Key.V, shortcutKey)
        onNodeWithText("No Event has been copied.").assertExists()
        edited.clipboard.text = """{"kubrikoCreator": "event", "event": {"type": "fromTheFuture"}}"""
        press(Key.V, shortcutKey)
        onNodeWithText("What was copied can't be read", substring = true).assertExists()
        assertEquals(listOf(alpha), edited.events)
    }

    @Test
    fun aRefusedPasteSaysWhy() = editing(alpha) { edited ->
        eventRow("alpha").performClick()
        edited.clipboard.text = BlockClipboard.textOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "half", kotlinBody = true))
        press(Key.V, shortcutKey)
        onNodeWithText("Can't paste here: half is written in Kotlin", substring = true).assertExists()
        assertEquals(listOf(alpha), edited.events)
    }

    /**
     * Goes with Tab from the button above the empty list into it.
     */
    private fun ComposeUiTest.tabIntoEmptyList() {
        onAllNodesWithContentDescription("Add Event").onFirst().requestFocus()
        press(Key.Tab)
    }

    @Test
    fun aTypeWithoutEventsTakesOneFromTheKeysWhichGoOnInTheList() = editing { edited ->
        tabIntoEmptyList()
        onNodeWithContentDescription("none yet. Paste adds a copied one here.", substring = true).assertExists()
        saveSnapshot("event-list-empty-focused")
        press(Key.V, shortcutKey)
        onNodeWithText("No Event has been copied.").assertExists()
        press(Key.Escape)
        onNodeWithText("No Event has been copied.").assertDoesNotExist()
        edited.clipboard.text = BlockClipboard.textOf(alpha)
        press(Key.V, shortcutKey)
        assertEquals(listOf(alpha), edited.events)
        press(Key.Delete)
        assertEquals(emptyList(), edited.events)
    }

    @Test
    fun theMenuOfATypeWithoutEventsOpensByKey() = editing { edited ->
        edited.clipboard.text = BlockClipboard.textOf(alpha)
        tabIntoEmptyList()
        press(Key.F10, Key.ShiftLeft)
        onNodeWithText("Paste").performClick()
        waitForIdle()
        assertEquals(listOf(alpha), edited.events)
    }

    @Test
    fun aPasteChosenBeforeTheClipboardIsReadStillPastes() = editing { edited ->
        edited.clipboard.text = BlockClipboard.textOf(alpha)
        val gate = CompletableDeferred<Unit>()
        edited.clipboard.gate = gate
        tabIntoEmptyList()
        press(Key.F10, Key.ShiftLeft)
        press(Key.Enter)
        assertEquals(emptyList(), edited.events)
        gate.complete(Unit)
        waitForIdle()
        assertEquals(listOf(alpha), edited.events)
    }

    @Test
    fun aTypeWithoutEventsTakesOneFromItsMenu() = editing { edited ->
        edited.clipboard.text = BlockClipboard.textOf(alpha)
        onAllNodesWithContentDescription("More options").onLast().performClick()
        waitForIdle()
        onNodeWithText("Paste").performClick()
        waitForIdle()
        assertEquals(listOf(alpha), edited.events)
    }
}
