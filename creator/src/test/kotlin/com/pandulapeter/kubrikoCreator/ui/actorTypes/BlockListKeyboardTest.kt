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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.withKeyDown
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.store.BlockClipboard
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.ReplaceBlocks
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.shortcutKey
import com.pandulapeter.kubrikoCreator.ui.theme.ThemeChoice
import kotlinx.coroutines.CompletableDeferred
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The Blocks of an Event selected and changed with the mouse and the keys, in the editor and through the real commands.
 */
@OptIn(ExperimentalTestApi::class)
class BlockListKeyboardTest {
    private val a = BlockDefinition.Log("alpha")
    private val b = BlockDefinition.Log("beta")
    private val c = BlockDefinition.Log("gamma")

    private fun editing(vararg blocks: BlockDefinition, theme: ThemeChoice = ThemeChoice.SYSTEM, checks: ComposeUiTest.(EditedType) -> Unit) {
        val edited = EditedType(ActorTypeDefinition("Ball", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = blocks.toList()))))
        uiTest(width = 1200, height = 700) {
            showing(theme) { edited.Editor() }
            checks(edited)
        }
    }

    private val EditedType.blocks get() = current.events.single().blocks

    private fun ComposeUiTest.press(key: Key, modifier: Key? = null) {
        onAllNodes(isRoot()).onFirst().performKeyInput { if (modifier == null) pressKey(key) else withKeyDown(modifier) { pressKey(key) } }
        waitForIdle()
    }

    private fun ComposeUiTest.clickRow(index: Int, isShift: Boolean = false) {
        val handle = onAllNodesWithContentDescription("Drag to move")[index]
        if (isShift) {
            onAllNodes(isRoot()).onFirst().performKeyInput { keyDown(Key.ShiftLeft) }
            handle.performClick()
            onAllNodes(isRoot()).onFirst().performKeyInput { keyUp(Key.ShiftLeft) }
        } else {
            handle.performClick()
        }
        waitForIdle()
    }

    @Test
    fun aClickedBlockIsRemovedByAKeyAndTheNextOneAfterIt() = editing(a, b, c) { edited ->
        clickRow(1)
        press(Key.Delete)
        assertEquals(listOf<BlockDefinition>(a, c), edited.blocks)
        press(Key.Backspace)
        assertEquals(listOf<BlockDefinition>(a), edited.blocks)
        assertEquals(2, edited.undoableSteps)
    }

    @Test
    fun aRunIsSelectedByTheKeysAndRemovedInOneStep() = editing(a, b, c) { edited ->
        clickRow(0)
        press(Key.DirectionDown, Key.ShiftLeft)
        press(Key.Delete)
        assertEquals(listOf<BlockDefinition>(c), edited.blocks)
        assertEquals(1, edited.undoableSteps)
    }

    @Test
    fun shiftClickSelectsUpToTheBlock() = editing(a, b, c) { edited ->
        clickRow(2)
        clickRow(1, isShift = true)
        press(Key.Delete)
        assertEquals(listOf<BlockDefinition>(a), edited.blocks)
    }

    @Test
    fun theCopyOfASectionIsSelectedAndCanBeMoved() = editing(BlockDefinition.If(), a, BlockDefinition.End, b) { edited ->
        clickRow(0)
        press(Key.D, shortcutKey)
        val section = listOf(BlockDefinition.If(), a, BlockDefinition.End)
        assertEquals(section + section + b, edited.blocks)
        press(Key.DirectionDown, Key.AltLeft)
        assertEquals(section + b + section, edited.blocks)
        press(Key.DirectionUp, Key.AltLeft)
        assertEquals(section + section + b, edited.blocks)
        assertEquals(3, edited.undoableSteps)
    }

    @Test
    fun everyBlockIsSelectedAndEscapeSelectsNone() = editing(a, BlockDefinition.If(), b, BlockDefinition.End) { edited ->
        clickRow(0)
        press(Key.A, shortcutKey)
        press(Key.Escape)
        press(Key.Delete)
        assertEquals(4, edited.blocks.size, "nothing is selected")
        press(Key.A, shortcutKey)
        press(Key.Delete)
        assertEquals(emptyList(), edited.blocks)
        assertEquals(1, edited.undoableSteps)
    }

    @Test
    fun aKeyInAFieldIsTheFields() = editing(a, b) { edited ->
        clickRow(0)
        onNodeWithText("beta").performClick()
        press(Key.MoveEnd)
        press(Key.Backspace)
        assertEquals(listOf<BlockDefinition>(a, BlockDefinition.Log("bet")), edited.blocks)
        press(Key.MoveHome)
        press(Key.Delete)
        assertEquals(listOf<BlockDefinition>(a, BlockDefinition.Log("et")), edited.blocks)
        press(Key.A, shortcutKey)
        press(Key.Delete)
        assertEquals(listOf<BlockDefinition>(a, BlockDefinition.Log("")), edited.blocks)
        press(Key.D, shortcutKey)
        press(Key.DirectionUp, Key.AltLeft)
        assertEquals(listOf<BlockDefinition>(a, BlockDefinition.Log("")), edited.blocks)
    }

    @Test
    fun enterGoesToTheBlocksFieldAndEscapeBackToTheList() = editing(a, b, c) { edited ->
        clickRow(0)
        press(Key.DirectionDown)
        press(Key.Enter)
        onNodeWithText("beta").assertIsFocused()
        press(Key.Escape)
        press(Key.Delete)
        assertEquals(listOf<BlockDefinition>(a, c), edited.blocks)
    }

    @Test
    fun escapeInAnotherBlocksFieldGoesToThatBlock() = editing(a, b, c) { edited ->
        clickRow(0)
        onNodeWithText("gamma").performClick()
        press(Key.Escape)
        press(Key.Delete)
        assertEquals(listOf<BlockDefinition>(a, b), edited.blocks)
    }

    @Test
    fun aBlockRemovedByAnotherIsNotFollowedByItsNeighborBeingRemoved() = editing(a, b, c) { edited ->
        clickRow(1)
        edited.commands.dispatch(Invocation(ReplaceBlocks, ReplaceBlocks.Input("Ball", 0, index = 1, count = 1)))
        waitForIdle()
        press(Key.Delete)
        assertEquals(listOf<BlockDefinition>(a, c), edited.blocks)
        press(Key.DirectionDown)
        press(Key.Delete)
        assertEquals(listOf<BlockDefinition>(a), edited.blocks)
    }

    @Test
    fun whatIsTypedWhileAnAiAddsABlockAboveStaysInItsBlock() = editing(a, b) { edited ->
        onNodeWithText("beta").performClick()
        press(Key.MoveEnd)
        val gate = CompletableDeferred<Unit>()
        edited.changeByAi(gate, Invocation(AddBlock, AddBlock.Input("Ball", 0, c, index = 0)))
        press(Key.Backspace)
        assertEquals(listOf<BlockDefinition>(a, b), edited.blocks)
        gate.complete(Unit)
        waitForIdle()
        assertEquals(listOf<BlockDefinition>(c, a, BlockDefinition.Log("bet")), edited.blocks)
        onNodeWithText("wasn't done", substring = true).assertDoesNotExist()
    }

    @Test
    fun whatWasTypedIntoABlockAnAiRemovedIsStillThereToCopy() = listOf(ThemeChoice.DARK to "dark", ThemeChoice.LIGHT to "light").forEach { (theme, name) ->
        editing(a, b, theme = theme) { edited ->
            onNodeWithText("beta").performClick()
            press(Key.MoveEnd)
            val gate = CompletableDeferred<Unit>()
            edited.changeByAi(gate, Invocation(RemoveBlock, RemoveBlock.Input("Ball", 0, 1)))
            press(Key.Backspace)
            press(Key.Backspace)
            gate.complete(Unit)
            waitForIdle()
            assertEquals(listOf<BlockDefinition>(a), edited.blocks)
            onNodeWithText(" in Ball. An AI agent changed or removed it first.", substring = true).assertExists()
            val typed = hasText("What you typed: be")
            val isSaid = SemanticsMatcher.expectValue(SemanticsProperties.LiveRegion, LiveRegionMode.Polite)
            onNode(isSaid and hasText("An AI agent changed or removed it first.", substring = true)).assertExists()
            onNode(typed and !isSaid and !hasAnyAncestor(isSaid)).assertExists()
            saveSnapshot("refused-edit-notes-$name")
            onNodeWithContentDescription("Close").performClick()
            waitForIdle()
            onNode(typed).assertDoesNotExist()
        }
    }

    @Test
    fun everythingTypedBehindAChangeThatTakesLongIsKept() = editing(a, b) { edited ->
        onNodeWithText("beta").performClick()
        press(Key.MoveEnd)
        val gate = CompletableDeferred<Unit>()
        edited.changeByAi(gate, Invocation(RemoveBlock, RemoveBlock.Input("Ball", 0, 0)))
        listOf("s", "t").forEach { letter ->
            onNode(isFocused()).performTextInput(letter)
            waitForIdle()
        }
        onNodeWithText("betast").assertExists()
        assertEquals(listOf<BlockDefinition>(a, b), edited.blocks)
        gate.complete(Unit)
        waitForIdle()
        assertEquals(listOf<BlockDefinition>(BlockDefinition.Log("betast")), edited.blocks)
        onNodeWithText("betast").assertExists()
    }

    @Test
    fun theMenuOpensByKeyForEveryBlockSelected() = editing(a, b, c) { edited ->
        clickRow(0)
        press(Key.DirectionDown, Key.ShiftLeft)
        press(Key.F10, Key.ShiftLeft)
        onNodeWithText("Duplicate").performClick()
        waitForIdle()
        assertEquals(listOf<BlockDefinition>(a, b, a, b, c), edited.blocks)
    }

    @Test
    fun theMenuOfABlockOutsideTheSelectionIsForThatBlock() = editing(a, b, c) { edited ->
        clickRow(0)
        onAllNodesWithContentDescription("Drag to move")[2].performMouseInput { rightClick() }
        waitForIdle()
        onNodeWithText("Remove").performClick()
        waitForIdle()
        assertEquals(listOf<BlockDefinition>(a, b), edited.blocks)
    }

    @Test
    fun aCopiedRunIsPastedAfterTheSelection() = editing(a, b, c) { edited ->
        clickRow(0)
        press(Key.DirectionDown, Key.ShiftLeft)
        press(Key.C, shortcutKey)
        press(Key.MoveEnd)
        press(Key.V, shortcutKey)
        assertEquals(listOf<BlockDefinition>(a, b, c, a, b), edited.blocks)
        assertEquals(1, edited.undoableSteps)
        press(Key.Delete)
        assertEquals(listOf<BlockDefinition>(a, b, c), edited.blocks, "what is pasted is selected")
    }

    @Test
    fun aCutRunIsRemovedOnlyOnceItIsOnTheClipboard() = editing(a, b, c) { edited ->
        clickRow(1)
        edited.clipboard.isBusy = true
        press(Key.X, shortcutKey)
        assertEquals(3, edited.blocks.size)
        onNodeWithText("Another app is using the clipboard, so nothing was copied or cut.", substring = true).assertExists()
        edited.clipboard.isBusy = false
        press(Key.X, shortcutKey)
        assertEquals(listOf<BlockDefinition>(a, c), edited.blocks)
        press(Key.Escape)
        press(Key.V, shortcutKey)
        assertEquals(listOf<BlockDefinition>(a, c, b), edited.blocks, "at the end with nothing selected")
        assertEquals(2, edited.undoableSteps)
    }

    @Test
    fun aFieldsCopyAndCutAreItsOwn() = editing(a, b) { edited ->
        clickRow(0)
        press(Key.C, shortcutKey)
        val copied = edited.clipboard.text
        onNodeWithText("beta").performClick()
        press(Key.C, shortcutKey)
        press(Key.X, shortcutKey)
        assertEquals(2, edited.blocks.size)
        assertEquals(copied, edited.clipboard.text)
    }

    @Test
    fun anEmptyEventTakesBlocksFromItsMenu() = editing { edited ->
        onNodeWithContentDescription("Blocks, none yet. Paste adds copied ones here.").assertExists()
        onNodeWithText("No Blocks yet", substring = true).performMouseInput { rightClick() }
        waitForIdle()
        onNodeWithText("No Blocks have been copied.").assertExists()
        // Closes the menu, which no key does without a window.
        onNodeWithText("No Blocks yet", substring = true).performMouseInput { click(Offset(1f, 1f)) }
        waitForIdle()
        onNodeWithText("Paste").assertDoesNotExist()
        edited.clipboard.text = BlockClipboard.textOf(listOf(a, b))
        onNodeWithText("No Blocks yet", substring = true).performMouseInput { rightClick() }
        waitForIdle()
        onNodeWithText("Paste").performClick()
        waitForIdle()
        assertEquals(listOf<BlockDefinition>(a, b), edited.blocks)
        assertEquals(1, edited.undoableSteps)
    }

    @Test
    fun aPasteChosenBeforeTheClipboardIsReadStillPastes() = editing(a) { edited ->
        edited.clipboard.text = BlockClipboard.textOf(listOf(b))
        val gate = CompletableDeferred<Unit>()
        edited.clipboard.gate = gate
        onAllNodesWithContentDescription("Drag to move").onFirst().performMouseInput { rightClick() }
        waitForIdle()
        onNodeWithText("Paste after this").performClick()
        waitForIdle()
        assertEquals(listOf<BlockDefinition>(a), edited.blocks)
        gate.complete(Unit)
        waitForIdle()
        assertEquals(listOf<BlockDefinition>(a, b), edited.blocks)
    }

    @Test
    fun aPasteOfNothingThatCanBePastedSaysWhy() = editing(a) { edited ->
        clickRow(0)
        press(Key.V, shortcutKey)
        onNodeWithText("No Blocks have been copied.").assertExists()
        edited.clipboard.text = """{"kubrikoCreator": "blocks", "formatVersion": 1000000, "blocks": [{"type": "removeSelf"}]}"""
        press(Key.V, shortcutKey)
        onNodeWithText("What was copied is from a newer Kubriko Creator", substring = true).assertExists()
        saveSnapshot("block-list-paste-from-newer-creator")
        assertEquals(listOf<BlockDefinition>(a), edited.blocks)
    }

    @Test
    fun aRefusedPasteSaysWhy() = editing(a) { edited ->
        clickRow(0)
        edited.clipboard.text = BlockClipboard.textOf(listOf(BlockDefinition.RemoveOther))
        press(Key.V, shortcutKey)
        onNodeWithText("Can't paste here: ", substring = true).assertExists()
        saveSnapshot("blocks-paste-refused")
        assertEquals(listOf<BlockDefinition>(a), edited.blocks)
        press(Key.DirectionDown)
        mainClock.advanceTimeBy(1_000)
        waitForIdle()
        onNodeWithText("Can't paste here: ", substring = true).assertDoesNotExist()
    }

    @Test
    fun aSelectionLooksWhole() = listOf(ThemeChoice.DARK to "dark", ThemeChoice.LIGHT to "light").forEach { (theme, name) ->
        editing(a, BlockDefinition.If(), b, BlockDefinition.End, c, theme = theme) {
            clickRow(0)
            press(Key.DirectionDown, Key.ShiftLeft)
            saveSnapshot("blocks-selected-$name")
            clickRow(1)
            saveSnapshot("blocks-selected-structure-$name")
            onNodeWithText("gamma").performClick()
            waitForIdle()
            saveSnapshot("blocks-selected-unfocused-$name")
        }
    }
}
