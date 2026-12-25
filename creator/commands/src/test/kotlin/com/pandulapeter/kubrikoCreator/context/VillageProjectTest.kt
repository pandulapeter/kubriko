/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */

@file:OptIn(EditorMutation::class)

package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.actors.DefinitionKinds
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.context.VillageProject.build
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.scenes.SceneStore
import com.pandulapeter.kubrikoCreator.template.NewProjectRequest
import com.pandulapeter.kubrikoCreator.template.ProjectGenerator
import com.pandulapeter.kubrikoCreator.template.ProjectTemplate
import com.pandulapeter.kubrikoCreator.testing.testConfiguration
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

class VillageProjectTest {
    private val directory = ProjectGenerator(testConfiguration(), wrapperInstaller = { _, _, _ -> }).create(
        NewProjectRequest(name = "Village", packageName = VillageProject.PACKAGE_NAME, parentDirectory = testDirectory(), template = ProjectTemplate.BLANK, isUnderVersionControl = false),
    )

    @Test
    fun theCommandsMakeTheVillageWithNothingWrongInIt() = runTest {
        val executor = build(directory)
        assertEquals(VillageFixture.types.sortedBy { it.name }, storedTypes())
        assertEquals(listOf(VillageFixture.baker), storedCast())
        assertEquals(listOf(VillageFixture.bread), storedConversations())
        // It has no screenplay, which is all there is to say about it.
        assertEquals(emptyList(), executor.context.healthFindings().filter { it.kind != HealthFinding.Kind.UNMENTIONED })
    }

    @Test
    fun undoingEveryCommandLeavesTheEmptyProjectAndRedoingThemMakesTheVillageAgain() = runTest {
        val empty = projectFiles()
        val executor = build(directory)
        val village = projectFiles()
        val steps = executor.history.value.undoable.size
        repeat(steps) { executor.undo() }
        executor.context.blockTypes?.awaitWrites()
        assertEquals(emptyList(), storedTypes())
        assertEquals(Json.parseToJsonElement(empty.getValue(SCENE_FILE)), Json.parseToJsonElement(projectFiles().getValue(SCENE_FILE)))
        repeat(steps) { executor.redo() }
        executor.context.blockTypes?.awaitWrites()
        assertEquals(village, projectFiles())
    }

    private fun storedTypes() = checkNotNull(BlockTypeStore.open(directory)).load().types.sortedBy { it.name }

    private fun storedCast() = checkNotNull(BlockTypeStore.open(directory)).load().definitions[DefinitionKinds.CAST]

    private fun storedConversations() = checkNotNull(BlockTypeStore.open(directory)).load().definitions[DefinitionKinds.CONVERSATIONS]

    private fun projectFiles() = directory.walk().filter { it.isFile }.associate { it.relativeTo(directory).invariantSeparatorsPath to it.readText() }

    private companion object {
        val SCENE_FILE = File(SceneStore.DEFAULT_SCENE_DIRECTORY, "${VillageFixture.SCENE}.json").invariantSeparatorsPath
    }
}
