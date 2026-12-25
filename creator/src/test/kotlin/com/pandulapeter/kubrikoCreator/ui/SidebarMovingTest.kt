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

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import androidx.compose.ui.test.withKeyDown
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SidebarMovingTest {
    private val moves = mutableListOf<Pair<String, String>>()
    private val folderMoves = mutableListOf<Pair<String, String>>()
    private val dragState = SidebarDragState().apply {
        onMoveToFolder = { _, name, folder -> moves += name to folder }
        onMoveFolder = { _, path, folder -> folderMoves += path to folder }
    }

    private fun ComposeUiTest.showSidebar(actorTypeFolders: Set<String>) = showing {
        ProjectSidebar(
            modifier = Modifier.fillMaxSize(),
            resources = emptyMap(),
            folderGroups = folderTreeGroups(
                types = listOf(ActorTypeDefinition(name = "Ball"), ActorTypeDefinition(name = "Bat", folder = "enemies/flying")).map(SidebarType::of),
                typeFolders = mapOf(BlockTypeKind.ACTOR to actorTypeFolders),
                selectedTypeName = null,
                sceneNames = listOf("Intro"),
                sceneFolders = emptySet(),
                openSceneName = null,
            ),
            folderActions = FolderTreeActions(
                onSelected = { _, _ -> },
                onSelectionCleared = {},
                onCreateItem = { _, _ -> null },
                onCreateFolder = { _, _ -> null },
                onRenameFolder = { _, _, _ -> null },
                onDeleteFolder = { _, _, _ -> },
                onRenameItem = { _, _, _ -> null },
                onDeleteItem = { _, _ -> },
            ),
            documentActions = DocumentActions(onOpen = {}, onCreate = { _, _ -> null }, onRename = { _, _ -> null }, onDelete = {}, onAddToScreenplay = {}),
            dragState = dragState,
        )
    }

    private fun ComposeUiTest.askToMove(row: String) {
        onNodeWithText(row).performMouseInput { rightClick() }
        waitForIdle()
        onNodeWithText("Move to folder…").performClick()
        waitForIdle()
    }

    @Test
    fun aRowsMenuMovesItToAnyFolderOfItsGroupOrOutOfThem() = uiTest(width = 300, height = 600) {
        showSidebar(setOf("cave"))
        askToMove("Ball")
        onNodeWithText("Out of every folder").assertDoesNotExist()
        saveSnapshot("sidebar-move-to-folder")
        onNodeWithText("enemies/flying").performClick()
        waitForIdle()
        askToMove("Bat")
        onNodeWithText("Out of every folder").performClick()
        waitForIdle()
        assertEquals(listOf("Ball" to "enemies/flying", "Bat" to ""), moves)
        askToMove("Intro")
        onNodeWithText("There is no other folder", substring = true).assertExists()
        saveSnapshot("sidebar-move-to-folder-none")
    }

    @Test
    fun theKeyboardMovesTheRowItIsAtToAFolderSearchedFor() = uiTest(width = 300, height = 640) {
        showSidebar((1..12).mapTo(HashSet()) { "room $it" })
        fun press(keys: List<Key>) = keys.forEach { key ->
            onAllNodes(isRoot()).onLast().performKeyInput { pressKey(key) }
            waitForIdle()
        }
        onNodeWithText("Ball").performClick()
        onAllNodes(isRoot()).onLast().performKeyInput { withKeyDown(Key.ShiftLeft) { pressKey(Key.F10) } }
        waitForIdle()
        press(listOf(Key.DirectionDown, Key.DirectionDown, Key.Enter))
        onNode(hasSetTextAction() and isFocused()).performTextInput("room 12")
        press(listOf(Key.Enter))
        assertEquals(listOf("Ball" to "room 12"), moves)
    }

    @Test
    fun aFolderIsNeverOfferedItselfOrWhatIsInIt() {
        val module = SidebarModule(
            path = "",
            folderGroups = mapOf(FolderGroup.ACTOR_TYPES to FolderTreeGroupState(items = listOf("Bat" to "enemies/flying"), folders = setOf("cave"))),
            resources = emptyMap(),
            resourceTrees = mapOf(ResourceGroup.SOUNDS to FolderTreeGroupState(items = listOf("files/sounds/ui/tap.wav" to "sounds/ui"), folders = setOf("sounds"), root = "sounds")),
            resourceGroups = listOf(ResourceGroup.SOUNDS),
            creatingGroups = FolderGroup.entries.toSet(),
            documents = listOf("NOTES.md", "docs/combat/PLAN.md"),
        )
        val moving = SidebarMoving(listOf(module, module.copy(path = "tools", documents = listOf("tools/README.md"))), dragState)
        fun offered(moved: SidebarDragState.Dragged) = moving.foldersFor(moved).map { it.path to it.shownPath }
        assertEquals(listOf("cave" to "cave"), offered(SidebarDragState.Dragged("enemies", FolderGroup.ACTOR_TYPES, folder = "", isFolder = true)))
        assertEquals(listOf("" to "", "cave" to "cave"), offered(SidebarDragState.Dragged("enemies/flying", FolderGroup.ACTOR_TYPES, folder = "enemies", isFolder = true)))
        assertEquals(listOf("sounds" to ""), offered(SidebarDragState.Dragged("files/sounds/ui/tap.wav", FolderGroup.SOUNDS, folder = "sounds/ui")))
        assertEquals(
            listOf("docs" to "docs", "docs/combat" to "docs/combat", "tools" to "tools"),
            offered(SidebarDragState.Dragged("NOTES.md", group = null, folder = "")),
        )
    }
}
