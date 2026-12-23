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
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

@OptIn(ExperimentalCoroutinesApi::class)
class DuplicatingTypesTest {
    private val ball = ActorTypeDefinition(
        name = "Ball",
        description = "Bounces.",
        width = 30f,
        properties = listOf(PropertyDefinition.Number("speed", 4f)),
        events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.RemoveSelf))),
        folder = "toys",
    )
    private val created = mutableListOf<String>()

    private fun TestScope.controllerOf(vararg types: BlockTypeDefinition): WorkspaceController {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        return workspaceController(
            project = CreatorProject(rootDirectory = testDirectory(), name = "game"),
            parentScope = CoroutineScope(backgroundScope.coroutineContext + dispatcher),
            ioDispatcher = dispatcher,
            blockTypeRepository = FakeBlockTypeRepository(types.toList()),
            openGitRepository = { null },
        ).also { runCurrent() }
    }

    @Test
    fun aCopyHasEverythingInTheSameFolderAndIsSelected() = runTest {
        val controller = controllerOf(ball)
        controller.creation.duplicateType("Ball") { created += it }
        assertEquals(ball.copy(name = "BallCopy"), controller.blockTypes!!["BallCopy"])
        assertEquals(WorkspaceSelection.BlockType("BallCopy"), controller.selection.current.value)
        assertEquals(listOf("BallCopy"), created)
    }

    @Test
    fun aCopyIsOneUndoStep() = runTest {
        val controller = controllerOf(ball)
        controller.creation.duplicateType("Ball") { created += it }
        controller.commands.undo()
        runCurrent()
        assertEquals(listOf("Ball"), controller.blockTypes!!.types.value.map { it.name })
        controller.commands.redo()
        runCurrent()
        assertEquals(ball.copy(name = "BallCopy"), controller.blockTypes!!["BallCopy"])
    }

    @Test
    fun namesTakenInAnotherCaseArePassedOver() = runTest {
        val controller = controllerOf(ball, ManagerTypeDefinition(name = "Ballcopy"))
        controller.creation.duplicateType("Ball") { created += it }
        controller.creation.duplicateType("Ballcopy") { created += it }
        assertEquals(listOf("BallCopy2", "BallcopyCopy"), created)
        assertEquals(ManagerTypeDefinition(name = "BallcopyCopy"), controller.blockTypes!!["BallcopyCopy"])
    }

    @Test
    fun aTypeWithABlockWrittenInKotlinIsNotCopied() = runTest {
        val controller = controllerOf(ball.copy(events = listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "half", kotlinBody = true))))
        controller.creation.duplicateType("Ball") { created += it }
        assertNull(controller.blockTypes!!["BallCopy"])
        assertEquals(emptyList(), created)
    }
}
