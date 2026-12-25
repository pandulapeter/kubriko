/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.customEvents

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventReceivers
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.customEvents.CreateCustomEvent
import com.pandulapeter.kubrikoCreator.commands.customEvents.DeleteCustomEvent
import com.pandulapeter.kubrikoCreator.commands.customEvents.RenameCustomEvent
import com.pandulapeter.kubrikoCreator.commands.folders.CreateFolder
import com.pandulapeter.kubrikoCreator.commands.folders.DeleteFolder
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.commands.folders.RenameFolder
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.LocalUsageFinder
import com.pandulapeter.kubrikoCreator.ui.ProjectVocabulary
import com.pandulapeter.kubrikoCreator.ui.SidebarDragState
import com.pandulapeter.kubrikoCreator.ui.components.PanelLayout
import com.pandulapeter.kubrikoCreator.ui.dragOnto
import com.pandulapeter.kubrikoCreator.workspace.Reveal
import com.pandulapeter.kubrikoCreator.workspace.RevealedPlace
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class CustomEventsEditorTest {
    private val hit = CustomEventDefinition("Hit", description = "Something hit it.", parameters = listOf(PropertyDefinition.Number("damage", 1f)), hasSender = true)
    private val levelUp = CustomEventDefinition("LevelUp")
    private val enemy = ActorTypeDefinition("Enemy", events = listOf(EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit")))
    private val player = ActorTypeDefinition("Player", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.SendEvent("Hit", EventReceivers.EVERYONE)))))

    private val sharedHit = EventDefinition(EventType.CUSTOM_BLOCK, name = "strike", blocks = listOf(BlockDefinition.SendEvent("Hit", EventReceivers.EVERYONE)))

    private var customEvents by mutableStateOf(listOf(levelUp, hit))
    private var folders by mutableStateOf(emptySet<String>())
    private val moves = mutableListOf<Triple<FolderGroup?, String, String>>()
    private val dragState = SidebarDragState().apply {
        onMoveToFolder = { group, name, folder -> moves += Triple(group, name, folder) }
    }
    private var isAnswering = false
    private var widths by mutableStateOf(emptyMap<String, Float>())
    private var revealed by mutableStateOf<Reveal?>(null)
    private val commands = mutableListOf<Invocation<*>>()
    private val opened = mutableListOf<String>()
    private val usagesAskedFor = mutableListOf<RelationSubject>()

    private fun showingEditor(checks: ComposeUiTest.() -> Unit) = uiTest(width = 1000, height = 600) {
        showing {
            CompositionLocalProvider(LocalUsageFinder provides { usagesAskedFor += it }) {
                CustomEventsEditor(
                    vocabulary = ProjectVocabulary(projectBlocks = listOf(sharedHit), customEvents = customEvents, customEventFolders = folders),
                    types = listOf(enemy, player),
                    onCommand = { invocation, onSuccess ->
                        commands += invocation
                        if (isAnswering) {
                            (invocation.input as? CreateCustomEvent.Input)?.let { customEvents = customEvents + CustomEventDefinition(it.name) }
                            onSuccess()
                        }
                    },
                    onCommandIfValid = { invocation ->
                        commands += invocation
                        (invocation.input as? RenameCustomEvent.Input)?.let { rename -> customEvents = customEvents.map { if (it.name == rename.oldName) it.copy(name = rename.newName) else it }.sortedBy { it.name } }
                        null
                    },
                    panelLayout = PanelLayout(widths, onSizeChange = { panel, width -> widths = widths + (panel.id to width.value) }, onSizeReset = { widths = widths - it.id }),
                    onTypeSelected = { opened += it },
                    dragState = dragState,
                    revealed = revealed,
                )
            }
        }
        waitForIdle()
        checks()
    }

    private fun ComposeUiTest.chooseFromTheMenuOf(customEvent: String, action: String) {
        onAllNodesWithText(customEvent).onFirst().performMouseInput { rightClick() }
        waitForIdle()
        onNodeWithText(action).performClick()
        waitForIdle()
    }

    private fun ComposeUiTest.press(key: Key) {
        onRoot().performKeyInput { pressKey(key) }
        waitForIdle()
    }

    @Test
    fun itListsTheCustomEventsAndShowsTheFirstWithWhoSendsAndReceivesIt() = showingEditor {
        onAllNodesWithText("Something hit it.").assertCountEquals(2)
        onNodeWithText("Sent by").assertExists()
        onNodeWithText("Received by").assertExists()
        saveSnapshot("custom-events-editor")
        onNodeWithText("LevelUp").performClick()
        waitForIdle()
        onNodeWithText("No Block sends it yet.").assertExists()
        onNodeWithContentDescription("Delete custom Event").performClick()
        onNodeWithContentDescription("New custom Event").performClick()
        waitForIdle()
        assertEquals(listOf(DeleteCustomEvent.Input("LevelUp"), CreateCustomEvent.Input("NewEvent")), commands.map { it.input })
    }

    @Test
    fun aTypeThatSendsOrReceivesItIsOpenedFromItsName() = showingEditor {
        onNodeWithText("Player").performClick()
        onNodeWithText("Enemy").performClick()
        onNodeWithText("Shared Blocks").performClick()
        assertEquals(listOf("Player", "Enemy", ProjectCustomBlocks.TYPE_NAME), opened)
    }

    @Test
    fun theMenuOfARowFindsTheUsagesOfItsCustomEventAndDeletesIt() = showingEditor {
        onNodeWithText("LevelUp").performMouseInput { rightClick() }
        waitForIdle()
        saveSnapshot("custom-events-row-menu")
        onNodeWithText("Find usages").performClick()
        waitForIdle()
        chooseFromTheMenuOf("LevelUp", "Delete custom Event")
        assertEquals(listOf<RelationSubject>(RelationSubject.CustomEvent("LevelUp")), usagesAskedFor)
        assertEquals(listOf<Any?>(DeleteCustomEvent.Input("LevelUp")), commands.map { it.input })
    }

    @Test
    fun renamingARowKeepsTheCustomEventShownWhereverTheNewNameIsListed() = showingEditor {
        chooseFromTheMenuOf("LevelUp", "Rename")
        saveSnapshot("custom-events-row-renaming")
        onNode(hasSetTextAction() and hasText("LevelUp")).performTextReplacement("Cheer")
        onNode(hasSetTextAction() and hasText("Cheer")).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals(listOf<Any?>(RenameCustomEvent.Input("LevelUp", "Cheer")), commands.map { it.input })
        onNodeWithText("Cheer").assertExists()
        onAllNodesWithText("Hit").assertCountEquals(2)
        chooseFromTheMenuOf("Hit", "Rename")
        onNode(hasSetTextAction() and hasText("Hit")).performTextReplacement("Struck")
        onNode(hasSetTextAction() and hasText("Struck")).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        onAllNodesWithText("Struck").assertCountEquals(2)
    }

    @Test
    fun f2RenamesTheFocusedRowAndEscapeKeepsItsName() = showingEditor {
        onNodeWithText("LevelUp").performClick()
        press(Key.F2)
        waitForIdle()
        onNode(hasSetTextAction() and hasText("LevelUp")).performKeyInput { pressKey(Key.Escape) }
        waitForIdle()
        onNode(hasSetTextAction() and hasText("LevelUp")).assertDoesNotExist()
        assertEquals(emptyList(), commands)
        onNode(hasText("LevelUp") and isFocused()).assertIsDisplayed()
    }

    @Test
    fun aRenamedRowHasTheFocusAgainEvenWhereItIsListedOutOfView() {
        customEvents = listOf(hit, levelUp) + (10..60).map { CustomEventDefinition("Other$it") }
        showingEditor {
            onNodeWithText("LevelUp").performClick()
            press(Key.F2)
            waitForIdle()
            onNode(hasSetTextAction() and hasText("LevelUp")).performTextReplacement("Zap")
            onNode(hasSetTextAction() and hasText("Zap")).performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            onNode(hasText("Zap") and isFocused()).assertIsDisplayed()
        }
    }

    @Test
    fun aCustomEventGoneWhileItIsRenamedComesBackAsARow() = showingEditor {
        chooseFromTheMenuOf("LevelUp", "Rename")
        customEvents = listOf(hit)
        waitForIdle()
        customEvents = listOf(hit, levelUp)
        waitForIdle()
        onNode(hasSetTextAction() and hasText("LevelUp")).assertDoesNotExist()
        onNodeWithText("LevelUp").assertExists()
    }

    @Test
    fun theyAreListedInTheirFoldersWhichTheKeyboardOpensAndCloses() {
        customEvents = listOf(hit.copy(folder = "combat/melee"), levelUp)
        folders = setOf("combat", "combat/melee", "story")
        showingEditor {
            listOf("combat", "melee", "story").forEach { onNodeWithText(it).assertExists() }
            saveSnapshot("custom-events-folders")
            onNodeWithText("LevelUp").performClick()
            press(Key.MoveHome)
            press(Key.DirectionLeft)
            onNodeWithText("melee").assertDoesNotExist()
            onNodeWithText("Hit").assertDoesNotExist()
            press(Key.DirectionRight)
            onNodeWithText("melee").assertExists()
        }
    }

    @Test
    fun renamingAnotherWithNoneChosenLeavesTheFolderOfTheOneShownClosed() {
        customEvents = listOf(hit.copy(folder = "combat"), levelUp)
        folders = setOf("combat")
        showingEditor {
            onNodeWithText("combat").performClick()
            waitForIdle()
            onAllNodesWithText("Hit").assertCountEquals(1)
            chooseFromTheMenuOf("LevelUp", "Rename")
            onNode(hasSetTextAction() and hasText("LevelUp")).performTextReplacement("Cheer")
            onNode(hasSetTextAction() and hasText("Cheer")).performKeyInput { pressKey(Key.Enter) }
            waitForIdle()
            onAllNodesWithText("Hit").assertCountEquals(1)
            onAllNodesWithText("Something hit it.").onFirst().assertExists()
        }
    }

    @Test
    fun theOneGoneToIsShownInItsFolderWhileTheFirstByNameOpensNone() {
        customEvents = listOf(hit.copy(folder = "combat"), levelUp.copy(folder = "story"))
        folders = setOf("combat", "story")
        showingEditor {
            onNodeWithText("combat").performClick()
            onNodeWithText("story").performClick()
            waitForIdle()
            onNodeWithText("LevelUp").assertDoesNotExist()
            onAllNodesWithText("Hit").assertCountEquals(1)
            revealed = Reveal(RevealedPlace.CustomEvent("LevelUp"))
            waitForIdle()
            onAllNodesWithText("LevelUp").assertCountEquals(2)
            onNodeWithText("Hit").assertDoesNotExist()
        }
    }

    @Test
    fun aCustomEventIsMovedByItsMenuOrByDraggingItOntoAFolder() {
        folders = setOf("combat")
        showingEditor {
            chooseFromTheMenuOf("LevelUp", "Move to folder…")
            onAllNodesWithText("combat").onLast().performClick()
            waitForIdle()
            dragOnto("LevelUp", "combat")
            assertEquals(List(2) { Triple<FolderGroup?, String, String>(FolderGroup.CUSTOM_EVENTS, "LevelUp", "combat") }, moves)
        }
    }

    @Test
    fun foldersAreMadeRenamedAndDeletedWhereTheyAreListed() {
        customEvents = listOf(hit.copy(folder = "combat"), levelUp)
        folders = setOf("combat", "empty")
        showingEditor {
            chooseFromTheMenuOf("Custom Events", "New folder")
            waitForIdle()
            onNode(hasSetTextAction() and isFocused()).performTextInput("story")
            press(Key.Enter)
            chooseFromTheMenuOf("combat", "Rename")
            onNode(hasSetTextAction() and hasText("combat")).performTextReplacement("fights")
            press(Key.Enter)
            chooseFromTheMenuOf("combat", "Delete folder")
            chooseFromTheMenuOf("empty", "Delete folder")
            val group = FolderGroup.CUSTOM_EVENTS
            assertEquals(
                listOf<Any?>(
                    CreateFolder.Input(group, "story"),
                    RenameFolder.Input(group, "combat", "fights"),
                    DeleteFolder.Input(group, "combat"),
                    DeleteFolder.Input(group, "empty", keepsContents = true),
                ),
                commands.map { it.input },
            )
        }
    }

    @Test
    fun aNewOneIsShownWithItsNameReadyToBeTypedOver() {
        isAnswering = true
        showingEditor {
            onNodeWithContentDescription("New custom Event").performClick()
            waitForIdle()
            onNode(hasSetTextAction() and hasText("NewEvent") and isFocused()).performTextReplacement("Cheer")
            press(Key.Enter)
            assertEquals(listOf<Any?>(CreateCustomEvent.Input("NewEvent"), RenameCustomEvent.Input("NewEvent", "Cheer")), commands.map { it.input })
            onNode(hasText("Cheer") and isFocused()).assertIsDisplayed()
        }
    }

    @Test
    fun theListIsResizedByItsSplitterAndItsWidthIsKept() = showingEditor {
        val grip = onNodeWithContentDescription("Drag to resize", substring = true)
        fun left() = grip.fetchSemanticsNode().positionInRoot.x
        val before = left()
        grip.performTouchInput {
            down(center)
            moveBy(Offset(60f, 0f))
            moveBy(Offset(60f, 0f))
            up()
        }
        waitForIdle()
        assertEquals(setOf("customEvents"), widths.keys)
        assertTrue(left() > before + 60f, "the splitter moves with the list's edge")
        saveSnapshot("custom-events-resized")
    }

    @Test
    fun withNoneItSaysWhatOneIs() {
        customEvents = emptyList()
        showingEditor { onNodeWithText("No custom Events yet", substring = true).assertExists() }
    }
}
