/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypes
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.coroutines.test.runTest
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs

/**
 * Which steps stay in the history when they can't be made.
 */
@OptIn(EditorMutation::class)
class RefusedStepsTest {
    private val ball = CommandTarget.BlockType("Ball")

    @Test
    fun aStepThatFailsAfterItChangedSomethingIsGoneAtOnce() = runTest {
        val context = commandContext(ActorTypeDefinition("Ball", width = 1f))
        val executor = CommandExecutor(context, testScope())
        executor.execute(undoneBy(ball) { fail("half", context.blockTypes!!) })
        assertIs<CommandOutcome.Rejected>(executor.step(isUndo = true))
        assertEquals(emptyList(), executor.history.value.undoable)
    }

    @Test
    fun aStepThatFailsStaysOnlyIfWhatItTouchesTellsThatNothingChanged() = runTest {
        listOf(ball to 1, CommandTarget.Project to 0, null to 0).forEach { (target, kept) ->
            val executor = CommandExecutor(commandContext(ActorTypeDefinition("Ball")), testScope())
            executor.execute(undoneBy(target) { fail("nothing") })
            assertIs<CommandOutcome.Rejected>(executor.step(isUndo = true))
            assertEquals(kept, executor.history.value.undoable.size, "A step touching $target")
        }
    }

    @Test
    fun aStepGoesOnlyOnceTheSameThingRefusesItAgain() = runTest {
        val reasons = ArrayDeque(listOf("one", "other", "other"))
        val executor = CommandExecutor(commandContext(ActorTypeDefinition("Ball")), testScope())
        executor.execute(undoneBy(ball) { fail(reasons.removeFirst()) })
        val kept = List(3) {
            executor.step(isUndo = true)
            executor.history.value.undoable.size
        }
        assertEquals(listOf(1, 1, 0), kept)
    }

    @Test
    fun aRefusedRedoDoesntMakeARefusedUndoStartOver() = runTest {
        val executor = CommandExecutor(commandContext(ActorTypeDefinition("Ball")), testScope())
        executor.execute(undoneBy(ball) { fail("undo") })
        executor.execute(undoneBy(ball) { Applied(inverse = invocation(ball) { fail("redo") }) })
        assertIs<CommandOutcome.Success>(executor.step(isUndo = true))
        fun steps() = executor.history.value.let { it.undoable.size to it.redoable.size }
        val left = listOf(true, false, true, false).map { isUndo ->
            assertIs<CommandOutcome.Rejected>(executor.step(isUndo))
            steps()
        }
        assertEquals(listOf(1 to 1, 1 to 1, 0 to 1, 0 to 0), left)
    }

    /**
     * What the disk says of a failed write names the temporary file, which is another one every time.
     */
    @Test
    fun aFileThatCantBeWrittenTwiceIsTheSameReason() = runTest {
        val context = commandContext()
        val file = File(context.project.rootDirectory, "notes.txt").apply { writeText("old") }
        val executor = CommandExecutor(context, testScope())
        executor.execute(Invocation(ReplaceFiles, ReplaceFiles.Input(mapOf("notes.txt" to null))))
        val inTheWay = File(file, "inside.txt").apply { parentFile.mkdirs() }.apply { writeText("new") }
        val kept = List(2) {
            assertIs<CommandOutcome.Rejected>(executor.step(isUndo = true))
            executor.history.value.undoable.size
        }
        assertEquals(listOf(1, 0), kept)
        assertEquals("new", inTheWay.readText())
    }

    /**
     * Fails for [reason], once it changed the type Ball in [types], if given.
     */
    private fun fail(reason: String, types: BlockTypes? = null): Applied {
        types?.put(ActorTypeDefinition("Ball", width = 2f))
        return Applied.failed(Rejection(CommandProblem.FAILED, reason))
    }

    /**
     * A change of [target] that changes nothing, and is undone by [undo].
     */
    private fun undoneBy(target: CommandTarget?, undo: () -> Applied) = invocation(target) { Applied(inverse = invocation(target, undo)) }

    private fun invocation(target: CommandTarget?, apply: () -> Applied) = Invocation(
        object : WriteCommand<NoInput> {
            override val name = "change"
            override val description = "change"
            override val inputSerializer = NoInput.serializer()

            override fun target(context: CommandContext, input: NoInput): CommandTarget? = target

            override fun validate(context: CommandContext, input: NoInput): Rejection? = null

            override fun retainedBytes(input: NoInput): Long = 0

            override suspend fun apply(context: CommandContext, input: NoInput): Applied = apply()
        },
        NoInput,
    )
}
