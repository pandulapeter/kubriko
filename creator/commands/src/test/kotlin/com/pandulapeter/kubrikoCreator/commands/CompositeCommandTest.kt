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
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetAppearance
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull

class CompositeCommandTest {
    private val ball = ActorTypeDefinition(name = "Ball")

    private fun composite(vararg parts: Invocation<*>) = Invocation(CompositeCommand, CompositeCommand.Input(parts.toList()))

    private fun width(width: Float) = Invocation(SetAppearance, SetAppearance.Input("Ball", width = width))

    private fun height(height: Float) = Invocation(SetAppearance, SetAppearance.Input("Ball", height = height))

    private val throwing = object : WriteCommand<NoInput> {
        override val name = "throwing"
        override val description = "Throws."
        override val inputSerializer = NoInput.serializer()

        override fun validate(context: CommandContext, input: NoInput): Rejection? = null

        override fun retainedBytes(input: NoInput): Long = 0

        override suspend fun apply(context: CommandContext, input: NoInput): Applied = throw IOException("Locked.")
    }

    private fun reporting(key: String, value: JsonElement, result: JsonElement = JsonNull) = Invocation(
        object : WriteCommand<NoInput> {
            override val name = "reporting"
            override val description = "Reports."
            override val inputSerializer = NoInput.serializer()

            override fun validate(context: CommandContext, input: NoInput): Rejection? = null

            override fun retainedBytes(input: NoInput): Long = 0

            override suspend fun apply(context: CommandContext, input: NoInput) = Applied(inverse = Invocation(this, NoInput), result = result, details = JsonObject(mapOf(key to value)))
        },
        NoInput,
    )

    @Test
    fun theListsInThePartsDetailsAreJoinedAndTheRestTakenFromTheLastPart() = runTest {
        val details = composite(
            reporting("deleted", JsonArray(listOf(JsonPrimitive("a")))),
            reporting("deleted", JsonArray(listOf(JsonPrimitive("b")))),
            reporting("note", JsonPrimitive("first")),
            reporting("note", JsonPrimitive("last")),
        ).apply(commandContext(ball)).details
        assertEquals(JsonObject(mapOf("deleted" to JsonArray(listOf(JsonPrimitive("a"), JsonPrimitive("b"))), "note" to JsonPrimitive("last"))), details)
    }

    @Test
    fun theResultIsTheMainPartsWhateverTheOthersReturn() = runTest {
        val context = commandContext(ball)
        val first = reporting("note", JsonPrimitive("a"), result = JsonPrimitive("first"))
        val second = reporting("note", JsonPrimitive("b"), result = JsonPrimitive("second"))
        assertEquals(JsonPrimitive("first"), composite(first, width(10f), second).apply(context).result)
        assertEquals(JsonPrimitive("second"), CompositeCommand.apply(context, CompositeCommand.Input(listOf(first, second, width(20f)), mainIndex = 1)).result)
        assertEquals(JsonNull, composite(width(30f), first).apply(context).result)
    }

    private fun rewriting(paths: Set<String>?) = Invocation(
        object : WriteCommand<NoInput> {
            override val name = "rewriting"
            override val description = "Rewrites files."
            override val inputSerializer = NoInput.serializer()

            override fun validate(context: CommandContext, input: NoInput): Rejection? = null

            override fun retainedBytes(input: NoInput): Long = 0

            override suspend fun apply(context: CommandContext, input: NoInput) = Applied(inverse = null, isRewritingFiles = true, rewrittenPaths = paths)
        },
        NoInput,
    )

    @Test
    fun theFilesThePartsRewroteAreJoinedAndAnyFileWhenOnePartMayHaveRewrittenAny() = runTest {
        val context = commandContext(ball)
        val joined = composite(rewriting(setOf("a.md")), width(10f), rewriting(setOf("b.md"))).apply(context)
        assertEquals(true to setOf("a.md", "b.md"), joined.isRewritingFiles to joined.rewrittenPaths)
        val any = composite(rewriting(setOf("a.md")), rewriting(null)).apply(context)
        assertEquals(true to null, any.isRewritingFiles to any.rewrittenPaths)
        val none = composite(width(20f)).apply(context)
        assertEquals(false to null, none.isRewritingFiles to none.rewrittenPaths)
    }

    @Test
    fun partsAreAppliedInOrderAndUndoneTogether() = runTest {
        val context = commandContext(ball)
        val changed = context.assertRoundTrip(composite(width(10f), height(20f), width(30f))) { context.blockTypes!!.actorType("Ball") }
        assertEquals(30f, changed!!.width)
        assertEquals(20f, changed.height)
    }

    @Test
    fun aPartIsValidatedAgainstWhatTheOnesBeforeItLeft() = runTest {
        val context = commandContext(ball)
        val composite = composite(
            Invocation(AddProperty, AddProperty.Input("Ball", PropertyDefinition.Number("x"))),
            Invocation(EditProperty, EditProperty.Input("Ball", "x", PropertyDefinition.Number("y"))),
        )
        assertNull(composite.validate(context))
        val properties = context.assertRoundTrip(composite) { context.blockTypes!!["Ball"]!!.properties }
        assertEquals(listOf(PropertyDefinition.Number("y")), properties)
    }

    @Test
    fun aRejectedPartRollsBackTheOnesBeforeIt() = runTest {
        val context = commandContext(ball)
        val applied = composite(width(10f), Invocation(EditProperty, EditProperty.Input("Ball", "x", PropertyDefinition.Number("y")))).apply(context)
        assertEquals(Rejection(LookupProblem.PROPERTY_UNKNOWN, "Ball", "x"), applied.failure)
        assertNull(applied.inverse)
        assertEquals(ball, context.blockTypes!!["Ball"])
    }

    private fun undoneBy(undo: (CommandContext) -> Applied, validateUndo: Rejection? = null) = Invocation(
        object : WriteCommand<NoInput> {
            override val name = "stuck"
            override val description = "Can't be undone."
            override val inputSerializer = NoInput.serializer()

            override fun validate(context: CommandContext, input: NoInput): Rejection? = null

            override fun retainedBytes(input: NoInput): Long = 0

            override suspend fun apply(context: CommandContext, input: NoInput) = Applied(
                inverse = Invocation(
                    object : WriteCommand<NoInput> {
                        override val name = "unstuck"
                        override val description = "Undoes it."
                        override val inputSerializer = NoInput.serializer()

                        override fun validate(context: CommandContext, input: NoInput): Rejection? = validateUndo

                        override fun retainedBytes(input: NoInput): Long = 0

                        override suspend fun apply(context: CommandContext, input: NoInput) = undo(context)
                    },
                    NoInput,
                ),
            )
        },
        NoInput,
    )

    @Test
    fun aPartWhoseUndoIsRejectedFailsTheChangeForWhatStaysAndReportsWhyItFailed() = runTest {
        val console = mutableListOf<ConsoleEntry>()
        val context = commandContext(ball, report = { console += it })
        val stuck = undoneBy(undo = { Applied(inverse = null) }, validateUndo = Rejection(CommandProblem.NO_REPOSITORY))
        val applied = composite(width(10f), stuck, Invocation(EditProperty, EditProperty.Input("Ball", "x", PropertyDefinition.Number("y")))).apply(context)
        assertEquals(Rejection(CommandProblem.CHANGE_PARTLY_UNDONE, "stuck"), applied.failure)
        assertNull(applied.inverse)
        assertEquals(listOf<ConsoleEntry>(ConsoleEntry.Status(LookupProblem.PROPERTY_UNKNOWN, isError = true, arguments = listOf("Ball", "x"))), console)
        assertEquals(ball, context.blockTypes!!["Ball"], "The parts before it are still undone.")
    }

    @Test
    fun aPartWhoseUndoFailsIsReportedWhenALaterPartThrows() = runTest {
        val console = mutableListOf<ConsoleEntry>()
        val context = commandContext(ball, report = { console += it })
        val stuck = undoneBy(undo = { Applied(inverse = null, failure = Rejection(CommandProblem.NO_REPOSITORY)) })
        val exception = assertFailsWith<IOException> { composite(stuck, width(10f), Invocation(throwing, NoInput)).apply(context) }
        assertEquals(1, exception.suppressed.size)
        assertEquals(listOf<ConsoleEntry>(ConsoleEntry.Status(CommandProblem.CHANGE_PARTLY_UNDONE, isError = true, arguments = listOf("stuck"))), console)
        assertEquals(ball, context.blockTypes!!["Ball"])
    }

    @Test
    fun aThrowingPartRollsBackTheOnesBeforeItAndIsThrownOn() = runTest {
        val context = commandContext(ball)
        assertFailsWith<IOException> { composite(width(10f), height(20f), Invocation(throwing, NoInput)).apply(context) }
        assertEquals(ball, context.blockTypes!!["Ball"])
    }

    private val unchanged = Invocation(
        object : WriteCommand<NoInput> {
            override val name = "unchanged"
            override val description = "Finds nothing to change."
            override val inputSerializer = NoInput.serializer()

            override fun validate(context: CommandContext, input: NoInput): Rejection? = null

            override fun retainedBytes(input: NoInput): Long = 0

            override suspend fun apply(context: CommandContext, input: NoInput) = Applied(inverse = null, isUnchanged = true)
        },
        NoInput,
    )

    private val unknownProperty = Invocation(EditProperty, EditProperty.Input("Ball", "x", PropertyDefinition.Number("y")))

    @Test
    fun aPartThatChangedNothingIsLeftOutOfTheRollback() = runTest {
        val context = commandContext(ball)
        val applied = composite(width(10f), unchanged, unknownProperty).apply(context)
        assertEquals(Rejection(LookupProblem.PROPERTY_UNKNOWN, "Ball", "x"), applied.failure)
        assertEquals(ball, context.blockTypes!!["Ball"])
    }

    @Test
    fun aPartThatChangedNothingIsLeftOutOfTheUndo() = runTest {
        val context = commandContext(ball)
        assertEquals(10f, context.assertRoundTrip(composite(unchanged, width(10f), unchanged)) { context.blockTypes!!.actorType("Ball")!!.width })
        assertEquals(false, composite(width(20f), unchanged).apply(context).isUnchanged)
    }

    @Test
    fun aPartWithoutAnUndoThatChangedSomethingIsStillNamed() = runTest {
        val context = commandContext(ball)
        val applied = composite(width(10f), unchanged, undoneBy(undo = { Applied(inverse = null) }, validateUndo = Rejection(CommandProblem.NO_REPOSITORY)), unknownProperty).apply(context)
        assertEquals(Rejection(CommandProblem.CHANGE_PARTLY_UNDONE, "stuck"), applied.failure)
    }

    @Test
    fun aCompositeWhosePartsAllChangedNothingIsUnchangedAndRecordsNoStep() = runTest {
        val context = commandContext(ball)
        val applied = composite(unchanged, unchanged).apply(context)
        assertEquals(true to null, applied.isUnchanged to applied.inverse)
        val executor = CommandExecutor(context, testScope())
        assertIs<CommandOutcome.Success>(executor.execute(composite(unchanged, unchanged)))
        assertEquals(CommandHistory(), executor.history.value)
    }

    @Test
    fun aCompositeIsOneStepNamedByItsFirstPartThatNeverMerges() = runTest {
        val context = commandContext(ball)
        val executor = CommandExecutor(context, testScope())
        assertIs<CommandOutcome.Success>(executor.execute(composite(width(10f), height(20f))))
        assertEquals(1, executor.history.value.undoable.size)
        assertEquals("set_appearance", executor.history.value.nextUndoCommandName)
        assertIs<CommandOutcome.Success>(executor.execute(width(15f)))
        assertEquals(2, executor.history.value.undoable.size)
        executor.step(isUndo = true)
        executor.step(isUndo = true)
        assertEquals(ball, context.blockTypes!!["Ball"])
        executor.step(isUndo = false)
        assertEquals(10f, context.blockTypes.actorType("Ball")!!.width)
    }
}
