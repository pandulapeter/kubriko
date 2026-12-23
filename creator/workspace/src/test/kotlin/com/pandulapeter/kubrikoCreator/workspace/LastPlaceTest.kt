/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.project.LocalProjectStore
import com.pandulapeter.kubrikoCreator.project.ProjectResource
import com.pandulapeter.kubrikoCreator.project.ResourceGroup
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

/**
 * A project opens on what was open when it was closed.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class LastPlaceTest {
    private val root = testDirectory()
    private val file = File(root, "${LocalProjectStore.FOLDER}/${LastPlace.FILE_NAME}")
    private val scenePath = "src/commonMain/composeResources/files/scenes/level.json"
    private val spritePath = "src/commonMain/composeResources/drawable/ball.png"

    private fun TestScope.open(typeName: String = "Ball", hasFiles: Boolean = true, ioDispatcher: CoroutineDispatcher? = null): WorkspaceController {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        fun resource(group: ResourceGroup, path: String) = group to listOf(ProjectResource(group, File(root, path), path))
        return workspaceController(
            project = CreatorProject(rootDirectory = root, name = "game"),
            parentScope = CoroutineScope(backgroundScope.coroutineContext + dispatcher),
            ioDispatcher = ioDispatcher ?: dispatcher,
            scanResources = { _, _ ->
                if (hasFiles) mapOf(resource(ResourceGroup.SCENES, scenePath), resource(ResourceGroup.SPRITES, spritePath), resource(ResourceGroup.DOCUMENTS, "NOTES.md")) else emptyMap()
            },
            blockTypeRepository = FakeBlockTypeRepository(listOf(ActorTypeDefinition(name = typeName))),
            openGitRepository = { null },
        )
    }

    private fun TestScope.leaveAt(place: WorkspaceSelection) {
        val controller = open().also { runCurrent() }
        controller.selection.show(place)
        runCurrent()
        controller.close()
        runCurrent()
    }

    private fun TestScope.reopened(typeName: String = "Ball", hasFiles: Boolean = true): WorkspaceSelection {
        val controller = open(typeName, hasFiles).also { runCurrent() }
        return controller.selection.current.value.also {
            controller.close()
            runCurrent()
        }
    }

    private fun keep(text: String) {
        file.parentFile.mkdirs()
        file.writeText(text)
    }

    @Test
    fun everythingTheCenterShowsIsThereTheNextTime() = runTest {
        File(root, "screenplay").mkdirs()
        File(root, "screenplay/hero.md").writeText("# The hero\n")
        listOf(
            WorkspaceSelection.BlockType("Ball"),
            WorkspaceSelection.Scene("level"),
            WorkspaceSelection.Page("hero"),
            WorkspaceSelection.Document("NOTES.md"),
            WorkspaceSelection.Sprite("drawable/ball.png"),
            WorkspaceSelection.CustomEvents,
            WorkspaceSelection.GameMap,
            WorkspaceSelection.None,
        ).forEach { place ->
            leaveAt(place)
            assertEquals(place, reopened(), "$place")
            assertEquals(place, reopened(), "Opening it and closing it again keeps $place.")
        }
    }

    @Test
    fun whatIsGoneShowsNothingAndIsShownAgainOnceItIsBack() = runTest {
        leaveAt(WorkspaceSelection.BlockType("Ball"))
        assertEquals(WorkspaceSelection.None, reopened(typeName = "Paddle"))
        assertEquals(WorkspaceSelection.BlockType("Ball"), reopened())
        File(root, "screenplay").mkdirs()
        val page = File(root, "screenplay/hero.md").apply { writeText("# The hero\n") }
        leaveAt(WorkspaceSelection.Page("hero"))
        page.delete()
        assertEquals(WorkspaceSelection.None, reopened())
        listOf(WorkspaceSelection.Scene("level"), WorkspaceSelection.Document("NOTES.md"), WorkspaceSelection.Sprite("drawable/ball.png")).forEach { place ->
            leaveAt(place)
            assertEquals(WorkspaceSelection.None, reopened(hasFiles = false), "$place")
        }
    }

    @Test
    fun whatIsShownBeforeTheProjectIsReadStays() = runTest {
        leaveAt(WorkspaceSelection.BlockType("Ball"))
        val controller = open(ioDispatcher = StandardTestDispatcher(testScheduler))
        controller.selection.openGameMap()
        runCurrent()
        assertEquals(WorkspaceSelection.GameMap, controller.selection.current.value)
    }

    @Test
    fun closingBeforeTheProjectIsReadKeepsWhatWasKept() = runTest {
        leaveAt(WorkspaceSelection.BlockType("Ball"))
        open(ioDispatcher = StandardTestDispatcher(testScheduler)).close()
        runCurrent()
        assertEquals(WorkspaceSelection.BlockType("Ball"), reopened())
    }

    @Test
    fun aFileThatCantBeReadOrNamesAnUnknownKindShowsNothingAndStaysUntilSomethingIsShown() = runTest {
        listOf("{", """{"kind":"timeline","name":"intro"}""", """{"kind":"type"}""", """{"kind":"scene","name":"gone"}""").forEach { text ->
            keep(text)
            assertEquals(WorkspaceSelection.None, reopened(), text)
            assertEquals(text, file.readText())
        }
        leaveAt(WorkspaceSelection.GameMap)
        assertEquals(WorkspaceSelection.GameMap, reopened())
    }

    @Test
    fun aProjectNothingWasShownInKeepsNothing() = runTest {
        assertEquals(WorkspaceSelection.None, reopened())
        assertFalse(file.exists())
    }
}
