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
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.rightClick
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class SidebarFilesTest {
    private val done = mutableListOf<String>()
    private val actions = FileActions(
        onCreateKotlin = { place, name -> if ('-' in name) Rejection(NameProblem.KOTLIN_FOLDER) else null.also { done += "create $name in ${place.folder} of ${place.packageName}" } },
        onCreate = { folder, name -> null.also { done += "create $name in $folder" } },
        onRename = { path, name -> null.also { done += "rename $path to $name" } },
        onDelete = { done += "delete $it" },
    )
    private val resources = mapOf(
        ResourceGroup.KOTLIN to listOf(
            ProjectResource(ResourceGroup.KOTLIN, File(GAME), GAME, "com.game"),
            ProjectResource(ResourceGroup.KOTLIN, File(MENU), MENU, "com.game.ui"),
        ),
        ResourceGroup.OTHER to listOf("gradle.properties", "config/rules.json").map { ProjectResource(ResourceGroup.OTHER, File(it), it) },
    )

    private fun ComposeUiTest.showingSidebar() = showing {
        ProjectSidebar(
            modifier = Modifier.fillMaxSize(),
            resources = resources,
            folderGroups = emptyMap(),
            folderActions = FolderTreeActions({ _, _ -> }, {}, { _, _ -> null }, { _, _ -> null }, { _, _, _ -> null }, { _, _, _ -> }, { _, _, _ -> null }, { _, _ -> }),
            dragState = SidebarDragState(),
            documentActions = DocumentActions(onOpen = {}, onCreate = { _, _ -> null }, onRename = { _, _ -> null }, onDelete = {}, onAddToScreenplay = {}),
            fileActions = actions,
        )
    }

    private fun ComposeUiTest.choose(row: String, action: String) {
        onNodeWithText(row).performMouseInput { rightClick() }
        onNodeWithText(action).performClick()
    }

    private fun ComposeUiTest.type(name: String) {
        onNode(hasSetTextAction() and isFocused()).performTextReplacement(name)
        onNode(hasSetTextAction() and isFocused()).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
    }

    @Test
    fun kotlinFilesAreMadeInThePackageOfTheRowRenamedAndDeleted() = uiTest(width = 300, height = 600) {
        showingSidebar()
        choose("Kotlin files", "New Kotlin file")
        type("Loop")
        choose("ui", "New Kotlin file")
        onNode(hasSetTextAction() and isFocused()).performTextReplacement("Hud")
        saveSnapshot("sidebar-new-kotlin-file")
        type("Hud")
        choose("Menu.kt", "New Kotlin file")
        type("Pause")
        choose("Game.kt", "Rename")
        type("Main")
        choose("Menu.kt", "Delete file")
        assertEquals(
            listOf(
                "create Loop in src/commonMain/kotlin/com/game of com.game",
                "create Hud in src/commonMain/kotlin/com/game/ui of com.game.ui",
                "create Pause in src/commonMain/kotlin/com/game/ui of com.game.ui",
                "rename $GAME to Main",
                "delete $MENU",
            ),
            done,
        )
    }

    @Test
    fun otherFilesAreMadeInTheFolderOfTheRowRenamedAndDeleted() = uiTest(width = 300, height = 600) {
        showingSidebar()
        choose("Other files", "New file")
        type("notes.txt")
        choose("config", "New file")
        type("levels.json")
        choose("rules.json", "New file")
        saveSnapshot("sidebar-new-file")
        type("more.json")
        choose("rules.json", "Rename")
        type("limits.json")
        choose("gradle.properties", "Delete file")
        assertEquals(
            listOf("create notes.txt in ", "create levels.json in config", "create more.json in config", "rename config/rules.json to limits.json", "delete gradle.properties"),
            done,
        )
    }

    @Test
    fun theNewMenuMakesAKotlinFileAndANameThatCantBeUsedIsKeptWithTheReason() = uiTest(width = 300, height = 600) {
        showingSidebar()
        onNodeWithContentDescription("New").performClick()
        onNodeWithText("New Kotlin file").performClick()
        type("ui-menu/Hud")
        assertEquals(emptyList(), done)
        onNodeWithText("Name a folder of Kotlin files", substring = true).assertExists()
        type("ui/Hud")
        assertEquals(listOf("create ui/Hud in src/commonMain/kotlin/com/game of com.game"), done)
    }

    private companion object {
        const val GAME = "src/commonMain/kotlin/com/game/Game.kt"
        const val MENU = "src/commonMain/kotlin/com/game/ui/Menu.kt"
    }
}
