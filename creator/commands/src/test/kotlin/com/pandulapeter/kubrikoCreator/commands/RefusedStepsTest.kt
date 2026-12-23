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
