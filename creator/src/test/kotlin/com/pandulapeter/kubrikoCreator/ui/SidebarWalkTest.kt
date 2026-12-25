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

import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.withKeyDown
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * The sidebar walked with the keyboard, inside an element that takes the focus back whenever nothing in it has it, as the
 * workspace does.
 */
@OptIn(ExperimentalTestApi::class)
class SidebarWalkTest {
    private val opened = mutableListOf<String>()
    private val renamed = mutableListOf<Pair<String, String>>()
    private val keysLeft = mutableListOf<Key>()
    private var offersCopies = false
    private var types by mutableStateOf(listOf(ActorTypeDefinition(name = "Ball"), ActorTypeDefinition(name = "Bat", folder = "enemies"), ActorTypeDefinition(name = "Paddle")))
    private var sounds by mutableStateOf(listOf("files/hit.wav", "files/win.wav"))

    private fun showingTheSidebar(height: Int = 600, block: ComposeUiTest.() -> Unit) = uiTest(width = 300, height = height) {
        showing {
            Column(Modifier.historyShortcutTarget().onKeyEvent { event -> false.also { keysLeft += event.key } }) {
                ProjectSidebar(
                    modifier = Modifier.weight(1f),
                    resources = mapOf(ResourceGroup.SOUNDS to sounds.map { path -> "src/commonMain/composeResources/$path".let { ProjectResource(ResourceGroup.SOUNDS, File(it), it) } }),
                    folderGroups = folderTreeGroups(
                        types = types.map(SidebarType::of),
                        typeFolders = emptyMap(),
                        selectedTypeName = null,
                        sceneNames = listOf("Intro"),
                        sceneFolders = emptySet(),
                        openSceneName = null,
                    ),
                    folderActions = FolderTreeActions(
                        onSelected = { _, name -> opened += name },
                        onSelectionCleared = {},
                        onCreateItem = { _, name -> null.also { types = types + ActorTypeDefinition(name = name) } },
                        onCreateFolder = { _, _ -> null },
                        onRenameFolder = { _, path, newName -> null.also { types = types.map { if (it.folder == path) it.copy(folder = newName) else it } } },
                        onDeleteFolder = { _, _, _ -> },
                        onRenameItem = { _, name, newName -> null.also { renamed += name to newName } },
                        onDeleteItem = { _, name -> types = types.filter { it.name != name } },
                        onDuplicate = { _: FolderGroup, name: String, onCreated: (String) -> Unit ->
                            types = types.flatMap { if (it.name == name) listOf(it, it.copy(name = "${name}Copy")) else listOf(it) }
                            onCreated("${name}Copy")
                        }.takeIf { offersCopies },
                    ),
                    documentActions = DocumentActions(onOpen = {}, onCreate = { _, _ -> null }, onRename = { _, _ -> null }, onDelete = {}, onAddToScreenplay = {}),
                    dragState = SidebarDragState(),
                )
                TextButton(onClick = {}) { Text("After") }
            }
        }
        block()
    }

    /**
     * Presses [key] where the focus is: in the menu open over the sidebar, if one is.
     */
    private fun ComposeUiTest.press(key: Key) {
        onAllNodes(isRoot()).onLast().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    private fun ComposeUiTest.walkTo(name: String) {
        onNode(hasSetTextAction()).requestFocus()
        press(Key.DirectionDown)
        repeat(40) {
            if (onAllNodes(hasText(name) and isFocused()).fetchSemanticsNodes().isNotEmpty()) return
            press(Key.DirectionDown)
        }
        onNodeWithText(name).assertIsFocused()
    }

    private val field = hasSetTextAction() and isFocused()

    @Test
    fun arrowKeysMoveAndEnterOpens() = showingTheSidebar {
        walkTo("Ball")
        saveSnapshot("sidebar-walked")
        press(Key.Enter)
        press(Key.DirectionDown)
        press(Key.Enter)
        assertEquals(listOf("Ball", "Paddle"), opened)
        walkTo("enemies")
        press(Key.DirectionLeft)
        onNodeWithText("Bat").assertDoesNotExist()
        onNodeWithText("enemies").assertIsFocused()
        press(Key.DirectionRight)
        press(Key.DirectionRight)
        onNodeWithText("Bat").assertIsFocused()
        press(Key.DirectionLeft)
        onNodeWithText("enemies").assertIsFocused()
        press(Key.Enter)
        onNodeWithText("Bat").assertDoesNotExist()
    }

    @Test
    fun theKeysGoOnFromTheRowThatWasClicked() = showingTheSidebar {
        onNodeWithText("Ball").performClick()
        press(Key.DirectionDown)
        press(Key.Enter)
        assertEquals(listOf("Ball", "Paddle"), opened)
    }

    @Test
    fun theLastRowIsScrolledIntoViewAndTheFirstOneToo() {
        types = (10..60).map { ActorTypeDefinition(name = "Type$it") }
        showingTheSidebar {
            walkTo("Type10")
            press(Key.MoveEnd)
            onNodeWithText("Kotlin files").assertIsDisplayed()
            press(Key.MoveHome)
            onNodeWithText("Actor types").assertIsDisplayed()
            onNodeWithText("Kotlin files").assertDoesNotExist()
        }
    }

    @Test
    fun f2RenamesARowAClickDoesNothingOnWhichHasTheFocusAgainOnceItsFileShowsUnderItsNewName() = showingTheSidebar {
        walkTo("hit.wav")
        press(Key.Enter)
        press(Key.F2)
        assertEquals(emptyList(), opened)
        onNode(field).performTextReplacement("zap")
        press(Key.Enter)
        assertEquals(listOf("files/hit.wav" to "zap"), renamed)
        sounds = listOf("files/win.wav")
        waitForIdle()
        onNode(hasText("win.wav") and isFocused()).assertDoesNotExist()
        sounds = listOf("files/win.wav", "files/zap.wav")
        waitForIdle()
        onNodeWithText("zap.wav").assertIsFocused()
        press(Key.F2)
        press(Key.Escape)
        onNodeWithText("zap.wav").assertIsFocused()
    }

    @Test
    fun aRenamedFolderAndANewItemHaveTheFocusOnceTheyAreNamed() = showingTheSidebar {
        walkTo("enemies")
        press(Key.F2)
        onNode(field).performTextReplacement("foes")
        press(Key.Enter)
        onNodeWithText("foes").assertIsFocused()
        onNodeWithText("Actor types").performMouseInput { rightClick() }
        onNodeWithText("New Actor type").performClick()
        onNode(field).performTextInput("Alien")
        press(Key.Enter)
        onNodeWithText("Alien").assertIsFocused()
    }

    @Test
    fun aRowBroughtBackLateLeavesTheFocusWhereTheUserTookIt() = showingTheSidebar {
        walkTo("hit.wav")
        press(Key.F2)
        onNode(field).performTextReplacement("zap")
        press(Key.Enter)
        onNode(hasSetTextAction()).requestFocus()
        sounds = listOf("files/win.wav", "files/zap.wav")
        waitForIdle()
        onNode(hasSetTextAction()).assertIsFocused()
        onNode(hasText("zap.wav") and isFocused()).assertDoesNotExist()
    }

    @Test
    fun theMenuOfTheRowIsOpenedWalkedAndLeftWithTheKeyboard() = showingTheSidebar {
        walkTo("Ball")
        onAllNodes(isRoot()).onFirst().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.F10) } }
        waitForIdle()
        onNodeWithText("Find usages").assertIsFocused()
        saveSnapshot("sidebar-walked-menu")
        press(Key.DirectionDown)
        press(Key.Enter)
        onNodeWithText("Find usages").assertDoesNotExist()
        onNode(field and hasText("Ball")).assertExists()
        press(Key.Escape)
        onNodeWithText("Ball").assertIsFocused()
        onAllNodes(isRoot()).onFirst().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.F10) } }
        waitForIdle()
        repeat(3) { press(Key.DirectionDown) }
        press(Key.Enter)
        onNodeWithText("Ball").assertDoesNotExist()
        onNodeWithText("Paddle").assertIsFocused()
    }

    @Test
    fun aFolderClosedOverTheRowHasTheKeys() = showingTheSidebar {
        walkTo("Bat")
        onNodeWithText("Actor types").performMouseInput { moveTo(center) }
        onAllNodesWithContentDescription("Collapse all").onFirst().performClick()
        waitForIdle()
        onNodeWithText("Bat").assertDoesNotExist()
        press(Key.DirectionDown)
        press(Key.DirectionUp)
        onNodeWithText("enemies").assertIsFocused()
    }

    @Test
    fun tabGoesFromTheRowToItsButtonsAndThenOutOfTheList() = showingTheSidebar {
        walkTo("Ball")
        press(Key.Tab)
        onNode(hasContentDescription("More options") and isFocused()).assertExists()
        press(Key.Tab)
        onNodeWithText("After").assertIsFocused()
        press(Key.Tab)
        onNode(hasText("Ball") and isFocused()).assertDoesNotExist()
    }

    @Test
    fun otherKeysAndShortcutsAreLeftToTheWorkspace() = showingTheSidebar {
        walkTo("Ball")
        keysLeft.clear()
        onAllNodes(isRoot()).onFirst().performKeyInput { withKeyDown(Key.CtrlLeft) { pressKey(Key.DirectionDown) } }
        press(Key.Insert)
        press(Key.DirectionDown)
        assertEquals(setOf(Key.CtrlLeft, Key.DirectionDown, Key.Insert), keysLeft.toSet())
        onNodeWithText("Paddle").assertIsFocused()
    }

    @Test
    fun theDuplicateKeyCopiesTheRowAndNamesTheCopyWhichEscapeLeavesAsItIs() {
        offersCopies = true
        showingTheSidebar {
            walkTo("Ball")
            pressWithPrimary(Key.D)
            onNode(field and hasText("BallCopy")).assertExists()
            saveSnapshot("sidebar-duplicated-naming")
            pressWithPrimary(Key.D)
            assertEquals(listOf("Ball", "BallCopy", "Bat", "Paddle"), types.map { it.name })
            press(Key.Escape)
            onNodeWithText("BallCopy").assertIsFocused()
            assertEquals(emptyList(), renamed)
        }
    }

    @Test
    fun typingOverACopysNameRenamesIt() {
        offersCopies = true
        showingTheSidebar {
            walkTo("Ball")
            pressWithPrimary(Key.D)
            onNode(field).performTextInput("Bomb")
            press(Key.Enter)
            assertEquals(listOf("BallCopy" to "Bomb"), renamed)
        }
    }

    @Test
    fun aTypeWithABlockWrittenInKotlinSaysWhyItIsNotCopied() {
        offersCopies = true
        types = listOf(ActorTypeDefinition(name = "Ball", events = listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "half", kotlinBody = true))))
        showingTheSidebar {
            walkTo("Ball")
            pressWithPrimary(Key.D)
            assertEquals(listOf("Ball"), types.map { it.name })
            onNodeWithText("Ball").performMouseInput { rightClick() }
            onNodeWithText("Its custom Block half is written in Kotlin, which can't be copied.").assertExists()
        }
    }

    @Test
    fun theDeleteKeyDeletesTheRowOnceAndLeavesTheKeysAtTheNextOne() = showingTheSidebar {
        walkTo("Ball")
        onAllNodes(isRoot()).onFirst().performKeyInput {
            keyDown(Key.Delete)
            advanceEventTime(1_000)
        }
        waitForIdle()
        assertEquals(listOf("Bat", "Paddle"), types.map { it.name })
        onNodeWithText("Paddle").assertIsFocused()
        onAllNodes(isRoot()).onFirst().performKeyInput { keyUp(Key.Delete) }
        press(Key.Backspace)
        assertEquals(listOf("Bat"), types.map { it.name })
    }

    @Test
    fun theDeleteKeyOnARowsButtonDeletesThatRow() = showingTheSidebar {
        walkTo("Paddle")
        press(Key.Tab)
        onNode(hasContentDescription("More options") and isFocused()).assertExists()
        press(Key.Delete)
        assertEquals(listOf("Ball", "Bat"), types.map { it.name })
    }

    @Test
    fun theDeleteKeyInANameBeingTypedOnlyChangesTheName() = showingTheSidebar {
        walkTo("Ball")
        press(Key.F2)
        press(Key.Delete)
        onNode(field and hasText("")).assertExists()
        assertEquals(listOf("Ball", "Bat", "Paddle"), types.map { it.name })
    }

    @Test
    fun theKeysWalkOnOnceWhatIsBeingRenamedIsGone() = showingTheSidebar {
        walkTo("Ball")
        press(Key.F2)
        types = types.filterNot { it.name == "Ball" }
        waitForIdle()
        walkTo("Bat")
        press(Key.Delete)
        assertEquals(listOf("Paddle"), types.map { it.name })
    }

    private fun ComposeUiTest.pressWithPrimary(key: Key) {
        onAllNodes(isRoot()).onFirst().performKeyInput { withKeyDown(if (isRunningOnMacOs) Key.MetaLeft else Key.CtrlLeft) { pressKey(key) } }
        waitForIdle()
    }
}
