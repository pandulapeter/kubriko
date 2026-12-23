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

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.commands.AskedAndRefused
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.MoveBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.FakeTextClipboard
import com.pandulapeter.kubrikoCreator.ui.LocalTextClipboard
import com.pandulapeter.kubrikoCreator.ui.theme.ThemeChoice
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class RefusedEditNotesTest {
    private val ball = ActorTypeDefinition("Ball", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Log("alpha"), BlockDefinition.Log("beta")))))
    private val edits = RefusedEdits()
    private val clipboard = FakeTextClipboard()

    private fun refuse(name: String, typed: String?, problem: CommandProblem = CommandProblem.CHANGED_MEANWHILE) =
        edits.add(RefusedEdit(EditorArea.BLOCKS, ball, AskedAndRefused(if (typed == null) MoveBlock.name else EditBlock.name, Rejection(problem, "Ball"), changedBy = null), EditedThing.Named(name), typed = typed))

    @Composable
    private fun Notes() = CompositionLocalProvider(LocalTextClipboard provides clipboard) {
        Column(modifier = Modifier.fillMaxSize()) {
            EditorNotes { RefusedEditNotes(edits.of(ball, EditorArea.BLOCKS), "Ball", edits::dismiss) }
            Text("The list")
        }
    }

    @Test
    fun oneNothingWasTypedForGoesOnItsOwnAndOneSomethingWasStays() = uiTest(width = 400, height = 400) {
        refuse("chosen", typed = null)
        refuse("written", typed = "abc")
        showing { Notes() }
        onNodeWithText("\"chosen\"", substring = true).assertExists()
        mainClock.advanceTimeBy(7_000)
        waitForIdle()
        onNodeWithText("\"chosen\"", substring = true).assertDoesNotExist()
        onNodeWithText("What you typed: abc").assertExists()
        onNodeWithContentDescription("Close").performClick()
        waitForIdle()
        onNodeWithText("What you typed: abc").assertDoesNotExist()
    }

    @Test
    fun oneRefusedAgainStaysOpenAndSaysWhatIsTypedNow() = uiTest(width = 400, height = 400) {
        val long = List(60) { "word$it" }.joinToString(" ")
        refuse("second", typed = "x", problem = CommandProblem.CHANGED_BESIDE)
        refuse("first", typed = long)
        showing { Notes() }
        onNodeWithText("A setting it depends on has been changed since.", substring = true).assertExists()
        onNodeWithContentDescription("Show all you typed").performClick()
        waitForIdle()
        refuse("first", typed = "$long more")
        waitForIdle()
        onNodeWithText("What you typed: $long more").assertExists()
        onNodeWithContentDescription("Show less").assertExists()
    }

    @Test
    fun aLongTextIsCutUntilAllOfItIsAskedForAndCopiedWhole() = listOf(ThemeChoice.DARK to "dark", ThemeChoice.LIGHT to "light").forEach { (theme, name) ->
        uiTest(width = 400, height = 400) {
            val long = List(60) { "word$it" }.joinToString(" ")
            refuse("written", typed = long)
            showing(theme) { Notes() }
            val text = onNodeWithText("What you typed: $long")
            val cut = text.getBoundsInRoot().let { it.bottom - it.top }
            assertTrue(cut < 60.dp, "$cut")
            saveSnapshot("refused-edit-long-$name")
            onNodeWithContentDescription("Copy").performClick()
            assertEquals(long, clipboard.text)
            onNodeWithContentDescription("Show all you typed").performClick()
            waitForIdle()
            onNodeWithContentDescription("Show less").assertExists()
        }
    }

    @Test
    fun howeverManyThereAreTheListStaysInSight() = listOf(ThemeChoice.DARK to "dark", ThemeChoice.LIGHT to "light").forEach { (theme, name) ->
        uiTest(width = 400, height = 400) {
            repeat(12) { refuse("text$it", typed = "typed$it") }
            showing(theme) { Notes() }
            assertTrue(onNodeWithText("The list").getUnclippedBoundsInRoot().top < 169.dp)
            assertTrue(onNodeWithText("What you typed: typed11").getBoundsInRoot().top < onNodeWithText("What you typed: typed10").getBoundsInRoot().top, "the newest first")
            saveSnapshot("refused-edits-many-$name")
        }
    }

    private fun ComposeUiTest.typeIntoRemovedBlock(edited: EditedType, gate: CompletableDeferred<Unit>) {
        onNodeWithText("beta").performClick()
        edited.changeByAi(gate, Invocation(RemoveBlock, RemoveBlock.Input("Ball", 0, 1)))
        onNode(isFocused()).performTextInput("s")
        waitForIdle()
    }

    @Test
    fun oneRefusedWhileAnotherTypeIsShownIsThereOnComingBackUnderAnyName() = uiTest(width = 1200, height = 700) {
        val edited = EditedType(ball)
        var isShown by mutableStateOf(true)
        showing {
            CompositionLocalProvider(LocalRefusedEdits provides remember { RefusedEdits() }) {
                if (isShown) edited.Editor() else Box(modifier = Modifier.padding(16.dp)) { Text("Another type") }
            }
        }
        val gate = CompletableDeferred<Unit>()
        typeIntoRemovedBlock(edited, gate)
        isShown = false
        waitForIdle()
        gate.complete(Unit)
        waitForIdle()
        edited.commands.dispatch(Invocation(RenameActorType, RenameActorType.Input("Ball", "Sphere")))
        waitForIdle()
        edited.name = "Sphere"
        isShown = true
        waitForIdle()
        onNodeWithText("What you typed: ", substring = true).assertExists()
        onNodeWithText("wasn't done to \"Write to the console\" in Sphere.", substring = true).assertExists()
    }
}
