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
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.NoInput
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource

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

    /**
     * Copies Ball while another change holds the change lock, which lets go after [meanwhile].
     */
    private fun TestScope.copyBehindAnotherChange(meanwhile: (WorkspaceController, TestTimeSource) -> Unit): WorkspaceController {
        val controller = controllerOf(ball, ActorTypeDefinition("Bat"))
        val timeSource = TestTimeSource()
        val gate = CompletableDeferred<Unit>()
        controller.commands.dispatch(Invocation(holdingTheLock(gate), NoInput))
        WorkspaceCreation(controller.commands, controller.selection, timeSource).duplicateType("Ball") { created += it }
        assertNull(controller.blockTypes!!["BallCopy"])
        meanwhile(controller, timeSource)
        runCurrent()
        gate.complete(Unit)
        runCurrent()
        assertNotNull(controller.blockTypes!!["BallCopy"])
        return controller
    }

    private fun holdingTheLock(gate: CompletableDeferred<Unit>) = object : WriteCommand<NoInput> {
        override val name = "gated"
        override val description = "gated"
        override val inputSerializer = NoInput.serializer()

        override fun validate(context: CommandContext, input: NoInput): Rejection? = null

        override fun retainedBytes(input: NoInput): Long = 0

        override suspend fun apply(context: CommandContext, input: NoInput): Applied {
            gate.await()
            return Applied(inverse = null)
        }
    }

    @Test
    fun aCopyThatHadToWaitAMomentIsStillShown() = runTest {
        val controller = copyBehindAnotherChange { _, time -> time += 200.milliseconds }
        assertEquals(WorkspaceSelection.BlockType("BallCopy"), controller.selection.current.value)
        assertEquals(listOf("BallCopy"), created)
    }

    @Test
    fun aCopyTakesNobodyAwayFromWhatTheyDoMeanwhile() = runTest {
        val late = copyBehindAnotherChange { _, time -> time += 5.seconds }
        assertEquals(WorkspaceSelection.None, late.selection.current.value)
        val elsewhere = copyBehindAnotherChange { controller, _ -> controller.selection.selectType("Bat") }
        assertEquals(WorkspaceSelection.BlockType("Bat"), elsewhere.selection.current.value)
        assertEquals(emptyList(), created)
    }

    @Test
    fun aTypeWithABlockWrittenInKotlinIsNotCopied() = runTest {
        val controller = controllerOf(ball.copy(events = listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "half", kotlinBody = true))))
        controller.creation.duplicateType("Ball") { created += it }
        assertNull(controller.blockTypes!!["BallCopy"])
        assertEquals(emptyList(), created)
    }
}
