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
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ProjectCustomBlocks
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.workspace.WorkspaceSelection
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * What is selected outside the sidebar is shown in it too.
 */
@OptIn(ExperimentalTestApi::class)
class SidebarRevealTest {
    private val folderActions = FolderTreeActions({ _, _ -> }, {}, { _, _ -> null }, { _, _ -> null }, { _, _, _ -> null }, { _, _, _ -> }, { _, _, _ -> null }, { _, _ -> })
    private val documentActions = DocumentActions(onOpen = {}, onCreate = { _, _ -> null }, onRename = { _, _ -> null }, onDelete = {}, onAddToScreenplay = {})
    private val manyTypes = (100..399).map { ActorTypeDefinition(name = "Brick$it") } + ActorTypeDefinition(name = "Bat", folder = "zone/night")

    private fun groupsOf(types: List<ActorTypeDefinition>, scenes: List<String> = emptyList()) = folderTreeGroups(
        types = types.map(SidebarType::of),
        typeFolders = emptyMap(),
        selectedTypeName = null,
        sceneNames = scenes,
        sceneFolders = emptySet(),
        openSceneName = null,
    )

    private fun ComposeUiTest.showingTypes(types: List<ActorTypeDefinition>, filter: SidebarFilterState = SidebarFilterState(), selection: () -> WorkspaceSelection) {
        val groups = groupsOf(types)
        val dragState = SidebarDragState()
        showing {
            ProjectSidebar(
                modifier = Modifier.fillMaxSize(),
                resources = emptyMap(),
                folderGroups = groups,
                folderActions = folderActions,
                documentActions = documentActions,
                dragState = dragState,
                selection = selection(),
                filter = filter,
            )
        }
    }

    @Test
    fun everythingTheCenterShowsHasItsRowAndWhatThatIsIn() {
        val kotlinPath = "game/src/desktopMain/kotlin/com/example/ui/Menu.kt"
        val kotlinFiles = listOf(
            ProjectResource(ResourceGroup.KOTLIN, File(kotlinPath), kotlinPath, kotlinPackage = "com.example.ui"),
            ProjectResource(ResourceGroup.KOTLIN, File("game/src/desktopMain/kotlin/com/example/Main.kt"), "game/src/desktopMain/kotlin/com/example/Main.kt", kotlinPackage = "com.example"),
        )
        val spritePath = "src/commonMain/composeResources/drawable/ship.png"
        val home = SidebarModule(
            path = "game",
            parent = "",
            folderGroups = groupsOf(listOf(ActorTypeDefinition(name = "Bat", folder = "enemies/flying")), scenes = listOf("caves/lake")),
            resources = mapOf(ResourceGroup.SPRITES to listOf(ProjectResource(ResourceGroup.SPRITES, File(spritePath), spritePath)), ResourceGroup.KOTLIN to kotlinFiles),
            resourceTrees = mapOf(ResourceGroup.SPRITES to FolderTreeGroupState(items = listOf("drawable/ship.png" to "ships"), folders = setOf("ships"))),
            resourceGroups = listOf(ResourceGroup.SPRITES, ResourceGroup.KOTLIN),
            creatingGroups = emptySet(),
            documents = listOf("game/notes/combat.md"),
            fixedRows = SidebarFixedRow.entries.toSet(),
        )
        val modules = listOf(SidebarModule(path = "", folderGroups = emptyMap(), resources = emptyMap(), resourceGroups = emptyList(), creatingGroups = emptySet()), home)
        val bands = listOf(SidebarKeys.module("game"), SidebarKeys.module(""))
        val types = SidebarKeys.folderGroup("game", FolderGroup.ACTOR_TYPES)
        val scenes = SidebarKeys.folderGroup("game", FolderGroup.SCENES)
        val sprites = SidebarKeys.resourceGroup("game", ResourceGroup.SPRITES)
        val kotlin = SidebarKeys.resourceGroup("game", ResourceGroup.KOTLIN)
        val documents = SidebarKeys.documents("game")
        val game = SidebarKeys.game("game")
        mapOf(
            WorkspaceSelection.BlockType("Bat") to SidebarReveal(SidebarKeys.itemRow(types, "Bat"), bands + SidebarKeys.folder(types, "enemies/flying") + SidebarKeys.folder(types, "enemies")),
            WorkspaceSelection.BlockType(ProjectCustomBlocks.TYPE_NAME) to SidebarReveal(SidebarKeys.sharedCustomBlocksRow(types), bands),
            WorkspaceSelection.Scene("caves/lake") to SidebarReveal(SidebarKeys.itemRow(scenes, "caves/lake"), bands + SidebarKeys.folder(scenes, "caves")),
            WorkspaceSelection.Document("game/notes/combat.md") to SidebarReveal(SidebarKeys.itemRow(documents, "game/notes/combat.md"), bands + SidebarKeys.folder(documents, "notes")),
            WorkspaceSelection.Sprite("drawable/ship.png") to SidebarReveal(SidebarKeys.itemRow(sprites, "drawable/ship.png"), bands + sprites + SidebarKeys.folder(sprites, "ships")),
            WorkspaceSelection.Code(kotlinPath) to SidebarReveal(
                SidebarKeys.folder(kotlin, kotlinPath),
                bands + kotlin + SidebarKeys.folder(kotlin, "container:DESKTOP/ui") + SidebarKeys.folder(kotlin, "container:DESKTOP"),
            ),
            WorkspaceSelection.CustomEvents to SidebarReveal(SidebarKeys.itemRow(game, "CUSTOM_EVENTS"), bands + game),
            WorkspaceSelection.Cast to SidebarReveal(SidebarKeys.itemRow(game, "CAST"), bands + game),
            WorkspaceSelection.Story to SidebarReveal(SidebarKeys.itemRow(game, "STORY"), bands + game),
            WorkspaceSelection.GameMap to SidebarReveal(SidebarKeys.itemRow(game, "GAME_MAP"), bands + game),
        ).forEach { (selection, reveal) -> assertEquals(reveal, sidebarRevealOf(selection, modules, isGrouped = true), "$selection") }
        assertEquals(listOf(SidebarKeys.folder(scenes, "caves")), sidebarRevealOf(WorkspaceSelection.Scene("caves/lake"), modules, isGrouped = false)?.openedKeys)
        listOf(WorkspaceSelection.None, WorkspaceSelection.BlockType("Ball"), WorkspaceSelection.Page("hero"), WorkspaceSelection.Code("build.gradle.kts")).forEach { assertNull(sidebarRevealOf(it, modules, isGrouped = true), "$it") }
    }

    @Test
    fun aTypeSelectedElsewhereIsScrolledToInItsClosedFolderWhichStaysClosedOnceClosedAgain() = uiTest(width = 300, height = 500) {
        var selection by mutableStateOf<WorkspaceSelection>(WorkspaceSelection.None)
        showingTypes(manyTypes) { selection }
        onNodeWithText("zone").performClick()
        onNodeWithText("Bat").assertDoesNotExist()
        selection = WorkspaceSelection.BlockType("Brick398")
        waitForIdle()
        onNodeWithText("Brick398").assertIsDisplayed()
        onNodeWithText("zone").assertDoesNotExist()
        selection = WorkspaceSelection.BlockType("Bat")
        waitForIdle()
        onNodeWithText("Bat").assertIsDisplayed()
        onNode(hasScrollAction() and !hasSetTextAction()).performScrollToNode(hasText("night"))
        onNodeWithText("night").performClick()
        onNodeWithText("Bat").assertDoesNotExist()
        waitForIdle()
        onNodeWithText("Bat").assertDoesNotExist()
    }

    @Test
    fun aRowInViewIsLeftWhereItIs() = uiTest(width = 300, height = 500) {
        var selection by mutableStateOf<WorkspaceSelection>(WorkspaceSelection.None)
        showingTypes(manyTypes) { selection }
        val top = onNodeWithText("Brick102").getBoundsInRoot().top
        selection = WorkspaceSelection.BlockType("Brick102")
        waitForIdle()
        assertEquals(top, onNodeWithText("Brick102").getBoundsInRoot().top)
    }

    @Test
    fun whatIsSelectedWhileTheSidebarIsFilteredIsShownOnceItIsCleared() = uiTest(width = 300, height = 500) {
        val filter = SidebarFilterState()
        var selection by mutableStateOf<WorkspaceSelection>(WorkspaceSelection.None)
        showingTypes(manyTypes, filter) { selection }
        onNodeWithText("zone").performClick()
        filter.query = "Brick2"
        selection = WorkspaceSelection.BlockType("Bat")
        waitForIdle()
        onNodeWithText("Bat").assertDoesNotExist()
        filter.query = ""
        waitForIdle()
        onNodeWithText("Bat").assertIsDisplayed()
    }

    @Test
    fun theSelectionIsShownOnceTheProjectIsRead() = uiTest(width = 300, height = 500) {
        var types by mutableStateOf(emptyList<ActorTypeDefinition>())
        val dragState = SidebarDragState()
        showing {
            ProjectSidebar(
                modifier = Modifier.fillMaxSize(),
                resources = emptyMap(),
                folderGroups = groupsOf(types),
                folderActions = folderActions,
                documentActions = documentActions,
                dragState = dragState,
                selection = WorkspaceSelection.BlockType("Brick350"),
            )
        }
        waitForIdle()
        types = manyTypes
        waitForIdle()
        onNodeWithText("Brick350").assertIsDisplayed()
    }
}
