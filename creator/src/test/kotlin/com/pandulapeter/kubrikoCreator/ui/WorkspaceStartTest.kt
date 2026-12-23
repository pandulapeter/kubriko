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

import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.commands.folders.FolderGroup
import com.pandulapeter.kubrikoCreator.project.ProjectModule
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.workspace.ProjectLayout
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class WorkspaceStartTest {
    private fun startOf(
        types: List<SidebarType> = emptyList(),
        sceneNames: List<String> = emptyList(),
        gamesFirstScene: String? = null,
    ) = workspaceStartOf(types, sceneNames, gamesFirstScene, newGroups = emptySet(), open = {}, startNew = {})

    private fun actorType(name: String, folder: String = "") = SidebarType(BlockTypeKind.ACTOR, name, folder)

    private fun managerType(name: String) = SidebarType(BlockTypeKind.MANAGER, name, folder = "")

    @Test
    fun theFirstOfEachKindIsTheOneOnTopInTheSidebar() {
        val start = startOf(
            types = listOf(managerType("Score"), actorType("Apple"), actorType("Wasp", "enemies"), actorType("bat", "enemies"), managerType("Audio")),
            sceneNames = listOf("credits", "levels/2", "levels/1"),
        )
        assertEquals("bat", start.firstActorType)
        assertEquals("Audio", start.firstManagerType)
        assertEquals("levels/1", start.firstScene)
    }

    @Test
    fun theSceneTheGameStartsWithComesFirstWhileThereIsOne() {
        val sceneNames = listOf("credits", "main")
        assertEquals("main", startOf(sceneNames = sceneNames, gamesFirstScene = "main").firstScene)
        assertEquals("credits", startOf(sceneNames = sceneNames, gamesFirstScene = "gone").firstScene)
    }

    @Test
    fun anEmptyProjectHasNoneOfThem() {
        val start = startOf(gamesFirstScene = "main")
        assertNull(start.firstActorType)
        assertNull(start.firstManagerType)
        assertNull(start.firstScene)
    }

    @Test
    fun newThingsAreOfferedOnlyWhereTheProjectCanMakeThem() {
        val types = setOf(FolderGroup.ACTOR_TYPES, FolderGroup.MANAGER_TYPES)
        assertEquals(types + FolderGroup.SCENES, ProjectLayout(typeModule = "game", sceneModule = "game", modules = mapOf("game" to ProjectModule(false))).newItemGroups)
        assertEquals(setOf(FolderGroup.SCENES), ProjectLayout(sceneModule = "game", modules = mapOf("game" to ProjectModule(true))).newItemGroups)
        assertEquals(emptySet(), ProjectLayout(sceneModule = "game", modules = mapOf("game" to ProjectModule(false))).newItemGroups)
    }

    @Test
    fun aSceneSeveralModulesHaveIsNamedOnce() {
        fun scene(module: String, name: String) = "$module/src/commonMain/composeResources/files/scenes/$name.json".let { ProjectResource(ResourceGroup.SCENES, File(it), it) }
        assertEquals(listOf("levels/1", "main"), sceneNamesOf(mapOf(ResourceGroup.SCENES to listOf(scene("game", "main"), scene("game", "levels/1"), scene("other", "main")))))
    }
}
