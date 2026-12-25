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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performMouseInput
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * Drags in a sidebar whose list is much taller than its window: a folder on top, then forty Actor types.
 */
@OptIn(ExperimentalTestApi::class)
class SidebarDragScrollTest {
    private val moves = mutableListOf<Pair<String, String>>()
    private val dragState = SidebarDragState().apply { onMoveToFolder = { _, name, folder -> moves += name to folder } }
    private var typeNames by mutableStateOf((10..49).map { "Type $it" })

    @AfterTest
    fun nothingIsLeftDragged() = assertNull(dragState.dragged)

    private fun ComposeUiTest.showSidebar() = showing {
        ProjectSidebar(
            modifier = Modifier.fillMaxSize(),
            resources = emptyMap(),
            folderGroups = folderTreeGroups(
                types = (typeNames.map { ActorTypeDefinition(name = it) } + ActorTypeDefinition(name = "Bat", folder = "enemies")).map(SidebarType::of),
                typeFolders = emptyMap(),
                selectedTypeName = null,
                sceneNames = emptyList(),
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

    private fun ComposeUiTest.pickUp(name: String) {
        val at = onNodeWithText(name).fetchSemanticsNode().boundsInRoot.center
        onRoot().performMouseInput {
            moveTo(at)
            press()
            moveBy(Offset(0f, 25f))
            moveBy(Offset(0f, 5f))
        }
        waitForIdle()
        assertEquals(name, dragState.dragged?.name)
    }

    private fun ComposeUiTest.dropOn(name: String) {
        val at = onNodeWithText(name).fetchSemanticsNode().boundsInRoot.center
        onRoot().performMouseInput {
            moveTo(at)
            release()
        }
        waitForIdle()
    }

    @Test
    fun aRowScrolledOutOfViewWhileItIsDraggedIsStillDropped() = uiTest(width = 300, height = 300) {
        showSidebar()
        onRoot().performMouseInput {
            moveTo(center)
            scroll(1_000f)
        }
        waitForIdle()
        pickUp("Type 45")
        onRoot().performMouseInput { scroll(-1_000f) }
        waitForIdle()
        dropOn("enemies")
        assertEquals(listOf("Type 45" to "enemies"), moves)
    }

    @Test
    fun aRowHeldAtTheEdgeOfTheListScrollsItToAFolderOutOfView() = uiTest(width = 300, height = 300) {
        showSidebar()
        onRoot().performMouseInput {
            moveTo(center)
            scroll(1_000f)
        }
        waitForIdle()
        pickUp("Type 45")
        onNodeWithText("enemies").assertDoesNotExist()
        onRoot().performMouseInput { moveTo(Offset(100f, 50f)) }
        waitUntil(timeoutMillis = 10_000) { onAllNodesWithText("enemies").fetchSemanticsNodes().isNotEmpty() }
        dropOn("enemies")
        assertEquals(listOf("Type 45" to "enemies"), moves)
    }

    @Test
    fun aRowThatGoesWhileItIsDraggedEndsItsDrag() = uiTest(width = 300, height = 460) {
        showSidebar()
        pickUp("Type 10")
        typeNames = typeNames - "Type 10" + "Renamed"
        waitForIdle()
        assertNull(dragState.dragged)
        onRoot().performMouseInput { release() }
        pickUp("Type 11")
        assertNotNull(dragState.dragged)
        dropOn("enemies")
        assertEquals(listOf("Type 11" to "enemies"), moves)
    }
}
