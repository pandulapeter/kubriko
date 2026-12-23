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
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NameProblem
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SpriteFiles
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CreateActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetAppearance
import com.pandulapeter.kubrikoCreator.commands.project.GetKubrikoApi
import com.pandulapeter.kubrikoCreator.commands.resources.EditSprite
import com.pandulapeter.kubrikoCreator.commands.resources.SaveSprite
import com.pandulapeter.kubrikoCreator.commands.resources.spriteImageFile
import com.pandulapeter.kubrikoCreator.commands.scenes.CreateScene
import com.pandulapeter.kubrikoCreator.commands.scenes.DeleteScene
import com.pandulapeter.kubrikoCreator.commands.scenes.PlaceActor
import com.pandulapeter.kubrikoCreator.commands.scenes.RemoveActor
import com.pandulapeter.kubrikoCreator.commands.scenes.SetActorValues
import com.pandulapeter.kubrikoCreator.commands.screenplay.CreatePage
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.project.ProjectProblem
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneChange
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.sprites.pixels.PixelImage
import com.pandulapeter.kubrikoCreator.sprites.pixels.SpriteFrames
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import java.io.File
import java.io.IOException
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class CommandExecutorTest {
    private val ball = ActorTypeDefinition(name = "Ball", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.SetVelocity(NumberValue.Fixed(1f), NumberValue.Fixed(1f))))))
    private val rejections = mutableListOf<Rejection>()

    private fun TestScope.executor(vararg definitions: ActorTypeDefinition) = commandContext(*definitions).let { context ->
        CommandExecutor(context = context, scope = testScope(), onRejected = { rejections += it }) to context
    }

    private fun CommandContext.names() = blockTypes!!.actorTypes.value.map { it.name }

    private fun width(width: Float) = Invocation(SetAppearance, SetAppearance.Input("Ball", width = width))

    @Test
    fun sceneChangesAreDeliveredOnce() = runTest {
        val context = commandContext()
        val delivered = mutableListOf<List<SceneChange>>()
        val executor = CommandExecutor(context = context, scope = testScope(), onSceneChanges = { delivered.add(it) })
        executor.execute(Invocation(CreateScene, CreateScene.Input("a")))
        assertEquals<List<List<SceneChange>>>(listOf(listOf(SceneChange.Written("a", isNew = true))), delivered)
        executor.step(isUndo = true)
        assertEquals(listOf(listOf(SceneChange.Written("a", isNew = true)), listOf(SceneChange.Deleted("a"))), delivered)
        executor.execute(Invocation(CreateActorType, ActorTypeDefinition("Ball")))
        assertEquals(2, delivered.size)
    }

    @Test
    fun changesAreUndoneAndRedoneInOrder() = runTest {
        val (executor, context) = executor()
        executor.execute(Invocation(CreateActorType, ActorTypeDefinition("Ball")))
        executor.execute(Invocation(CreateActorType, ActorTypeDefinition("Wall")))
        assertEquals("create_actor_type", executor.history.value.nextUndoCommandName)
        executor.undo()
        assertEquals(listOf("Ball"), context.names())
        executor.undo()
        assertEquals(emptyList(), context.names())
        assertNull(executor.history.value.nextUndoCommandName)
        executor.redo()
        assertEquals(listOf("Ball"), context.names())
        executor.redo()
        assertEquals(listOf("Ball", "Wall"), context.names())
        assertNull(executor.history.value.nextRedoCommandName)
    }

    @Test
    fun aWatchedDispatchTellsHowItWentAndReportsARejection() = runTest {
        val (executor, _) = executor()
        val events = mutableListOf<String>()
        fun create() = executor.dispatchWatching(Invocation(CreateActorType, ActorTypeDefinition("Ball")), onSuccess = { events += "made" }, onFailure = { events += "failed" })
        create()
        create()
        executor.closeAndAwaitIdle()
        create()
        assertEquals(listOf("made", "failed", "failed"), events)
        assertEquals(2, rejections.size)
    }

    @Test
    fun theUsersUndoTellsWhichActorsItBroughtBackOnceTheSceneIsWritten() = runTest {
        val context = commandContext()
        val wall = SceneActorEntry("Wall", """{"body":{"position":{"x":1.0,"y":2.0}}}""", "wall")
        @OptIn(EditorMutation::class)
        context.scenes.write("main", SceneDocument.format(listOf(wall)))
        val executor = CommandExecutor(context = context, scope = testScope(), onRejected = { rejections += it })
        val broughtBack = mutableListOf<Pair<ActorsBroughtBack, String?>>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { executor.broughtBack.collect { broughtBack += it to context.scenes.read("main") } }
        executor.execute(Invocation(RemoveActor, RemoveActor.Input("main", "wall")))
        executor.step(isUndo = true)
        executor.step(isUndo = false)
        assertEquals(emptyList<Pair<ActorsBroughtBack, String?>>(), broughtBack)
        executor.undo()
        runCurrent()
        assertEquals(listOf<Pair<ActorsBroughtBack, String?>>(ActorsBroughtBack("main", listOf(wall)) to SceneDocument.format(listOf(wall))), broughtBack)
        executor.redo()
        runCurrent()
        assertEquals(1, broughtBack.size)
    }

    @Test
    fun aSceneStepNamesTheActorsItChangedOncePlacedOnesHaveTheirIds() = runTest {
        val context = commandContext(ball)
        @OptIn(EditorMutation::class)
        context.scenes.write("main", "[]")
        val executor = CommandExecutor(context = context, scope = testScope(), onRejected = { rejections += it })
        executor.call("place_actor", buildJsonObject { put("scene", "main"); put("actorType", "Ball"); put("x", 1f); put("y", 2f) })
        val placedId = context.scenes.actors("main")!!.single().id
        executor.call("move_actor", buildJsonObject { put("scene", "main"); put("actorId", placedId); put("x", 3f); put("y", 4f) })
        executor.call("remove_actor", buildJsonObject { put("scene", "main"); put("actorId", placedId) })
        assertEquals(
            listOf(CommandTarget.Scene("main", listOf(placedId)), CommandTarget.Scene("main", listOf(placedId)), CommandTarget.Scene("main")),
            executor.aiSteps.value.map { it.target },
        )
    }

    @Test
    fun redoingAPlacementTellsWhichActorItBroughtBack() = runTest {
        val context = commandContext(ball)
        @OptIn(EditorMutation::class)
        context.scenes.write("main", "[]")
        val executor = CommandExecutor(context = context, scope = testScope(), onRejected = { rejections += it })
        val broughtBack = mutableListOf<ActorsBroughtBack>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { executor.broughtBack.collect(broughtBack::add) }
        executor.execute(Invocation(PlaceActor, PlaceActor.Input("main", "Ball", 1f, 2f, "ball")))
        executor.undo()
        executor.redo()
        runCurrent()
        assertEquals(listOf("ball"), broughtBack.single().actors.map { it.id })
    }

    @Test
    fun aCompositeChangeTellsWhatItsPartsBroughtBackIntoOneScene() {
        val ballEntry = SceneActorEntry("Ball", "{}", "ball")
        val wallEntry = SceneActorEntry("Wall", "{}", "wall")
        assertEquals(ActorsBroughtBack("main", listOf(ballEntry, wallEntry)), ActorsBroughtBack.merged(listOf(ActorsBroughtBack("main", listOf(ballEntry)), ActorsBroughtBack("main", listOf(wallEntry)))))
        assertNull(ActorsBroughtBack.merged(listOf(ActorsBroughtBack("main", listOf(ballEntry)), ActorsBroughtBack("other", listOf(wallEntry)))))
        assertNull(ActorsBroughtBack.merged(emptyList()))
        val ballAgain = ballEntry.copy(state = "{\"x\":1}")
        assertEquals(ActorsBroughtBack("main", listOf(ballAgain)), ActorsBroughtBack.merged(listOf(ActorsBroughtBack("main", listOf(ballEntry)), ActorsBroughtBack("main", listOf(ballAgain)))))
    }

    @Test
    fun aNewChangeClearsWhatCouldBeRedone() = runTest {
        val (executor, context) = executor(ball)
        executor.execute(width(10f))
        executor.undo()
        assertEquals("set_appearance", executor.history.value.nextRedoCommandName)
        executor.execute(Invocation(CreateActorType, ActorTypeDefinition("Wall")))
        assertNull(executor.history.value.nextRedoCommandName)
        assertEquals(listOf("Ball", "Wall"), context.names())
    }

    @Test
    fun consecutiveChangesOfTheSameFieldAreUndoneTogether() = runTest {
        val (executor, context) = executor(ball)
        listOf(1f, 12f, 123f).forEach { executor.execute(width(it)) }
        executor.execute(Invocation(SetAppearance, SetAppearance.Input("Ball", height = 5f)))
        listOf(2f, 3f).forEach { executor.execute(Invocation(EditBlock, EditBlock.Input("Ball", 0, 0, BlockDefinition.SetVelocity(NumberValue.Fixed(it), NumberValue.Fixed(1f))))) }
        assertEquals(3, executor.history.value.undoable.size)
        assertEquals("edit_block", executor.history.value.nextUndoCommandName)
        executor.undo()
        assertEquals(ball.events, context.blockTypes!!["Ball"]!!.events)
        executor.undo()
        executor.undo()
        assertEquals(ball, context.blockTypes["Ball"])
        executor.redo()
        assertEquals(123f, context.blockTypes.actorType("Ball")!!.width)
    }

    @Test
    fun rejectedChangesChangeNothingAndAreNotRecorded() = runTest {
        val (executor, context) = executor(ball)
        val outcome = executor.execute(Invocation(CreateActorType, ActorTypeDefinition("Ball", width = 5f)))
        assertEquals(CommandOutcome.Rejected(Rejection(NameProblem.TYPE_TAKEN)), outcome)
        assertEquals(listOf(ball), context.blockTypes!!.actorTypes.value)
        assertNull(executor.history.value.nextUndoCommandName)
    }

    @Test
    fun stepsThatNoLongerApplyAreReportedAndDropped() = runTest {
        val (executor, context) = executor(ball)
        executor.execute(Invocation(CreateActorType, ActorTypeDefinition("Wall")))
        executor.execute(width(10f))
        @OptIn(EditorMutation::class)
        context.blockTypes!!.delete("Ball")
        executor.undo()
        assertEquals(listOf(Rejection(CommandProblem.CHANGED_OUTSIDE, "Ball")), rejections)
        assertEquals("create_actor_type", executor.history.value.nextUndoCommandName)
        assertNull(executor.history.value.nextRedoCommandName)
        executor.undo()
        assertEquals(emptyList(), context.names())
    }

    @Test
    fun toolCallsAreDecodedValidatedAndRecorded() = runTest {
        val (executor, context) = executor(ball)
        val outcome = executor.call("set_appearance", buildJsonObject { put("actorType", "Ball"); put("color", "#112233"); put("shape", "rectangle") })
        assertIs<CommandOutcome.Success>(outcome)
        assertEquals(0xFF112233, context.blockTypes!!.actorType("Ball")!!.color)
        assertEquals("set_appearance", executor.history.value.nextUndoCommandName)
        val event = buildJsonObject { put("actorType", "Ball"); put("eventIndex", 0); put("blockIndex", 0); put("block", buildJsonObject { put("type", "jumpTo"); put("x", 5) }) }
        assertIs<CommandOutcome.Success>(executor.call("edit_block", event))
        assertEquals(BlockDefinition.JumpTo(NumberValue.Fixed(5f), NumberValue.Fixed(0f)), context.blockTypes["Ball"]!!.events[0].blocks[0])
    }

    @Test
    fun toolCallsAreRecordedAsStepsThatStartRunningAndNameWhatTheyReadOrChanged() = runTest {
        val (executor, _) = executor(ball)
        val running = mutableListOf<AiStep>()
        val collecting = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { executor.aiSteps.collect { steps -> steps.lastOrNull()?.takeIf { it.isRunning }?.let(running::add) } }
        executor.call("add_block", buildJsonObject { put("actorType", "Ball"); put("eventIndex", 0); put("block", buildJsonObject { put("type", "stop") }) })
        executor.call("add_event", buildJsonObject { put("actorType", "Wall"); put("type", "everyFrame") })
        executor.call("set_appearance", buildJsonObject { put("width", "wide") })
        collecting.cancel()
        assertEquals(
            listOf(
                AiStep(0, "add_block", CommandTarget.BlockType("Ball", 0, 1), isRunning = false, changesProject = true),
                AiStep(1, "add_event", CommandTarget.BlockType("Wall"), isRunning = false, changesProject = true, rejection = Rejection(LookupProblem.TYPE_MISSING, "Wall")),
            ),
            executor.aiSteps.value.take(2),
        )
        assertEquals(CommandProblem.INPUT_INVALID, executor.aiSteps.value[2].rejection?.reason)
        assertEquals(listOf(AiStep(0, "add_block", CommandTarget.BlockType("Ball", 0, 0), isRunning = true, changesProject = true)), running.take(1))
    }

    @Test
    fun stepsKeepWhereTheirCallCameFrom() = runTest {
        val (executor, _) = executor(ball)
        val origin = AiStepOrigin(conversationId = "conversation", toolCallId = "toolu_1")
        executor.call("read_console", buildJsonObject { }, origin)
        executor.call("set_appearance", buildJsonObject { put("width", "wide") }, origin)
        assertEquals(listOf(origin, origin), executor.aiSteps.value.map { it.origin })
    }

    @Test
    fun aWriteToolSaysTheRevisionAndWhatItChanged() = runTest {
        val (executor, _) = executor(ball)
        executor.execute(width(10f))
        val result = assertIs<CommandOutcome.Success>(executor.call("add_block", buildJsonObject { put("actorType", "Ball"); put("eventIndex", 0); put("block", buildJsonObject { put("type", "stop") }) })).result
        assertEquals(
            Json.parseToJsonElement("""{"revision":2,"changed":"add_block at Ball#0.1"}"""),
            result,
        )
        executor.step(isUndo = true)
        assertEquals(listOf(false, true, false), executor.changeLog.since(0).map { it.isByAi })
        assertEquals(ChangeRecord.Step.UNDO, executor.changeLog.since(0).last().step)
        assertEquals(3, executor.changeLog.revision)
    }

    @OptIn(EditorMutation::class)
    @Test
    fun aWriteToolNamesThePagesMentioningWhatItChanged() = runTest {
        val (executor, context) = executor(ball)
        context.screenplay.write("README", "The [ball](../.kubriko/actors/Ball.json) bounces.")
        context.screenplay.write("other", "Nothing about it.")
        val result = assertIs<CommandOutcome.Success>(executor.call("set_appearance", buildJsonObject { put("actorType", "Ball"); put("width", 40) })).result.jsonObject
        assertEquals(listOf("screenplay/README.md"), result.getValue("mentionedIn").jsonArray.map { it.jsonPrimitive.content })
        context.screenplay.write("README", "No mention any more.")
        val after = assertIs<CommandOutcome.Success>(executor.call("set_appearance", buildJsonObject { put("actorType", "Ball"); put("width", 30) })).result.jsonObject
        assertEquals(null, after["mentionedIn"])
    }

    @OptIn(EditorMutation::class)
    @Test
    fun aDeleteNamesThePagesThatStillMentionWhatItDeleted() = runTest {
        val (executor, context) = executor(ball)
        context.screenplay.write("README", "The [ball](../.kubriko/actors/Ball.json) bounces.")
        val result = assertIs<CommandOutcome.Success>(executor.call("delete_actor_type", buildJsonObject { put("actorType", "Ball") })).result.jsonObject
        assertEquals(listOf("screenplay/README.md"), result.getValue("mentionedIn").jsonArray.map { it.jsonPrimitive.content })
    }

    @Test
    fun aToolCallThatThrowsStillFinishesItsStep() = runTest {
        val failing = object : WriteCommand<NoInput> {
            override val name = "fail"
            override val description = "Fails."
            override val inputSerializer = NoInput.serializer()

            override fun validate(context: CommandContext, input: NoInput): Rejection? = null

            override fun retainedBytes(input: NoInput): Long = 0

            override suspend fun apply(context: CommandContext, input: NoInput): Applied = throw NotImplementedError("Broken.")
        }
        val executor = CommandExecutor(context = commandContext(), scope = testScope(), registry = CommandRegistry(listOf(failing)))
        assertFailsWith<NotImplementedError> { executor.call("fail", JsonObject(emptyMap())) }
        val step = executor.aiSteps.value.last()
        assertFalse(step.isRunning)
        assertEquals(CommandProblem.INTERNAL, step.rejection?.reason)
    }

    @Test
    fun anOutsideAiClientsChangeIsNotUndoneWithTheUsers() = runTest {
        val (executor, _) = executor(ball)
        executor.execute(width(10f))
        executor.call("set_appearance", buildJsonObject { put("actorType", "Ball"); put("width", 20) })
        assertEquals(2, executor.history.value.undoable.size)
        executor.execute(width(30f))
        executor.execute(width(40f))
        assertEquals(3, executor.history.value.undoable.size)
    }

    @Test
    fun theUsersOwnChangesAreNotAiSteps() = runTest {
        val (executor, _) = executor(ball)
        executor.execute(width(10f))
        executor.undo()
        assertEquals(emptyList(), executor.aiSteps.value)
    }

    @Test
    fun unknownToolsAndInvalidInputAreRejected() = runTest {
        val (executor, _) = executor(ball)
        assertEquals(CommandOutcome.Rejected(Rejection(LookupProblem.UNKNOWN, "fly")), executor.call("fly", JsonObject(emptyMap())))
        listOf(
            buildJsonObject { put("actorType", "Ball"); put("shape", "triangle") },
            buildJsonObject { put("actorType", "Ball"); put("speed", 3) },
            buildJsonObject { put("width", 3) },
            JsonObject(mapOf("actorType" to JsonPrimitive(3))),
        ).forEach { arguments ->
            val outcome = assertIs<CommandOutcome.Rejected>(executor.call("set_appearance", arguments))
            assertEquals(CommandProblem.INPUT_INVALID, outcome.rejection.reason)
        }
        assertNull(executor.history.value.nextUndoCommandName)
    }

    @Test
    fun changesAreRejectedWhileTheProjectMayNotBeChangedAndReadsStillWork() = runTest {
        val readOnly = Rejection(ProjectProblem.NEWER_FORMAT, "2.0.0")
        var rejection: Rejection? = null
        val context = commandContext(ball, rejectChanges = { rejection })
        val executor = CommandExecutor(context = context, scope = testScope(), onRejected = { rejections += it })
        executor.execute(width(10f))
        rejection = readOnly
        val create = Invocation(CreateActorType, ActorTypeDefinition("Wall"))
        assertEquals(readOnly, executor.validate(create))
        assertEquals(CommandOutcome.Rejected(readOnly), executor.execute(create))
        assertEquals(CommandOutcome.Rejected(readOnly), executor.step(isUndo = true))
        assertIs<CommandOutcome.Success>(executor.call("read_console", buildJsonObject { }))
        assertEquals(listOf("Ball"), context.names())
        rejection = null
        assertIs<CommandOutcome.Success>(executor.step(isUndo = true))
    }

    private fun command(name: String, target: CommandTarget? = null, apply: (NoInput) -> Applied) = object : WriteCommand<NoInput> {
        override val name = name
        override val description = name
        override val inputSerializer = NoInput.serializer()

        override fun target(context: CommandContext, input: NoInput): CommandTarget? = target

        override fun validate(context: CommandContext, input: NoInput): Rejection? = null

        override fun retainedBytes(input: NoInput): Long = 0

        override suspend fun apply(context: CommandContext, input: NoInput): Applied = apply(input)
    }

    @Test
    fun aThrowingCommandIsRejected() = runTest {
        val (executor, context) = executor(ball)
        val locked = command("locked") { throw IOException("Locked.") }
        assertEquals(CommandOutcome.Rejected(Rejection(CommandProblem.FAILED, "Locked.")), executor.execute(Invocation(locked, NoInput)))
        assertEquals(emptyList(), executor.history.value.undoable)
        assertIs<CommandOutcome.Success>(executor.execute(width(10f)))
        assertEquals(10f, context.blockTypes!!.actorType("Ball")!!.width)
    }

    @Test
    fun aStepThatFailsStaysUntilItFailsAgain() = runTest {
        val (executor, context) = executor()
        val throwing = command("throwing", target = CommandTarget.BlockType("Ghost")) { error("Broken.") }
        val revertedByThrowing = command("revertedByThrowing", target = CommandTarget.BlockType("Ghost")) { Applied(inverse = Invocation(throwing, NoInput)) }
        executor.execute(Invocation(CreateActorType, ActorTypeDefinition("Ball")))
        executor.execute(Invocation(revertedByThrowing, NoInput))
        val broken = CommandOutcome.Rejected(Rejection(CommandProblem.FAILED, "Broken."))
        assertEquals(broken, executor.step(isUndo = true))
        assertEquals(2, executor.history.value.undoable.size)
        executor.execute(Invocation(CreateActorType, ActorTypeDefinition("Wall")))
        assertIs<CommandOutcome.Success>(executor.step(isUndo = true))
        assertEquals(broken, executor.step(isUndo = true), "A change made since starts it over.")
        assertEquals(2, executor.history.value.undoable.size)
        assertEquals(broken, executor.step(isUndo = true))
        assertEquals(1, executor.history.value.undoable.size)
        assertIs<CommandOutcome.Success>(executor.step(isUndo = true))
        assertEquals(emptyList(), context.names())
    }

    @OptIn(EditorMutation::class)
    @Test
    fun whatWasDeletedComesBackOnceWhatIsInItsWayIsGone() = runTest {
        val (executor, context) = executor()
        context.scenes.write("cave", "[]")
        executor.execute(Invocation(CreateActorType, ActorTypeDefinition("Ball")))
        executor.execute(Invocation(DeleteScene, DeleteScene.Input("cave")))
        context.scenes.write("cave", "[ ]")
        val taken = changedOutside("cave")
        assertEquals(taken, executor.step(isUndo = true))
        assertEquals(listOf("create_actor_type", "delete_scene"), executor.history.value.undoable.map { it.commandName })
        context.scenes.delete("cave")
        assertIs<CommandOutcome.Success>(executor.step(isUndo = true))
        assertEquals("[]", context.scenes.read("cave"))
        assertIs<CommandOutcome.Success>(executor.step(isUndo = false))
        context.scenes.write("cave", "[ ]")
        repeat(2) { assertEquals(taken, executor.step(isUndo = true)) }
        assertEquals("[ ]", context.scenes.read("cave"), "Nothing is written over what took its place.")
        assertEquals(listOf("create_actor_type"), executor.history.value.undoable.map { it.commandName })
    }

    private class FailingDelivery {
        var failures = 0
        var failure: Throwable? = null
        val delivered = mutableListOf<List<SceneChange>>()
        val reported = mutableListOf<Throwable>()

        fun TestScope.executorOver(context: CommandContext) = CommandExecutor(
            context = context,
            scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler) + CoroutineExceptionHandler { _, problem -> reported += problem }),
            onSceneChanges = { changes ->
                if (failures > 0) {
                    failures--
                    throw failure ?: IllegalStateException("Not delivered.")
                }
                delivered += changes
            },
        )
    }

    private fun CommandContext.breaking(failure: Throwable = AssertionError("Broken.")) = command("breaking") {
        @OptIn(EditorMutation::class)
        scenes.write("level", "[]")
        throw failure
    }

    @Test
    fun aWatchedDispatchOfACommandThatThrowsSaysThatItFailedToo() = runTest {
        val context = commandContext()
        val thrown = mutableListOf<Throwable>()
        val executor = CommandExecutor(
            context = context,
            scope = CoroutineScope(backgroundScope.coroutineContext + SupervisorJob() + UnconfinedTestDispatcher(testScheduler) + CoroutineExceptionHandler { _, exception -> thrown += exception }),
        )
        var failures = 0
        executor.dispatchIfValidWatching(Invocation(context.breaking(), NoInput), onSuccess = {}, onFailure = { failures++ })
        executor.dispatchIfValidWatching(Invocation(context.breaking(CancellationException("Stopped.")), NoInput), onSuccess = {}, onFailure = { failures++ })
        assertEquals(2, failures)
        assertEquals(listOf<String?>("Broken."), thrown.map { it.message })
    }

    @Test
    fun aFailedDeliveryDoesntHideWhatTheChangeOrStepThrew() = runTest {
        val context = commandContext()
        val delivery = FailingDelivery().apply { failures = 2 }
        val executor = with(delivery) { executorOver(context) }
        val changeFailure = assertFailsWith<AssertionError> { executor.execute(Invocation(context.breaking(), NoInput)) }
        assertEquals(listOf("Not delivered."), changeFailure.suppressed.map { it.message })
        executor.execute(Invocation(command("revertedByBreaking") { Applied(inverse = Invocation(context.breaking(), NoInput)) }, NoInput))
        val stepFailure = assertFailsWith<AssertionError> { executor.step(isUndo = true) }
        assertEquals(listOf("Not delivered."), stepFailure.suppressed.map { it.message })
        assertEquals(emptyList(), delivery.reported)
    }

    @Test
    fun aDeliveryThrowingWhatTheChangeThrewThrowsItOnce() = runTest {
        val context = commandContext()
        val shared = AssertionError("Broken.")
        val delivery = FailingDelivery().apply {
            failures = 1
            failure = shared
        }
        val executor = with(delivery) { executorOver(context) }
        assertEquals(shared, assertFailsWith<AssertionError> { executor.execute(Invocation(context.breaking(shared), NoInput)) })
        assertEquals(emptyList(), shared.suppressed.toList())
    }

    @Test
    fun aFailedDeliveryOfACancelledChangeIsReportedUnlessItIsCancelledToo() = runTest {
        val context = commandContext()
        val delivery = FailingDelivery().apply { failures = 1 }
        val executor = with(delivery) { executorOver(context) }
        assertFailsWith<CancellationException> { executor.execute(Invocation(context.breaking(CancellationException("Stopped.")), NoInput)) }
        assertEquals(listOf("Not delivered."), delivery.reported.map { it.message })
        delivery.failures = 1
        delivery.failure = CancellationException("Also stopped.")
        assertFailsWith<CancellationException> { executor.execute(Invocation(context.breaking(CancellationException("Stopped.")), NoInput)) }
        assertEquals(1, delivery.reported.size)
    }

    @Test
    fun aReportThatThrowsFailsNeitherAChangeNorItsCancellation() = runTest {
        val context = commandContext()
        val executor = CommandExecutor(
            context = context,
            scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler) + CoroutineExceptionHandler { _, _ -> error("Not reported.") }),
            onSceneChanges = { throw IllegalStateException("Not delivered.") },
        )
        val cancellation = CancellationException("Stopped.")
        assertEquals(cancellation, assertFailsWith<CancellationException> { executor.execute(Invocation(context.breaking(cancellation), NoInput)) })
        assertIs<CommandOutcome.Success>(executor.execute(Invocation(CreateScene, CreateScene.Input("a"))))
    }

    @Test
    fun aDeliveryCancelledWithItsCallerCancelsAChangeThatWasMade() = runTest {
        val context = commandContext()
        lateinit var caller: Job
        val executor = CommandExecutor(
            context = context,
            scope = testScope(),
            onSceneChanges = {
                caller.cancel()
                throw CancellationException("Closing.")
            },
        )
        var outcome: CommandOutcome? = null
        caller = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler), start = CoroutineStart.LAZY) { outcome = executor.execute(Invocation(CreateScene, CreateScene.Input("a"))) }
        caller.start()
        assertTrue(caller.isCancelled)
        assertNull(outcome)
        assertEquals("create_scene", executor.history.value.nextUndoCommandName)
    }

    @Test
    fun aCancelledDeliveryIsntSuppressedIntoWhatTheChangeThrew() = runTest {
        val context = commandContext()
        val delivery = FailingDelivery().apply {
            failures = 1
            failure = CancellationException("A read that timed out.")
        }
        val executor = with(delivery) { executorOver(context) }
        val changeFailure = assertFailsWith<AssertionError> { executor.execute(Invocation(context.breaking(), NoInput)) }
        assertEquals(emptyList(), changeFailure.suppressed.toList())
        assertEquals(emptyList(), delivery.reported)
    }

    @Test
    fun aTimedOutDeliveryIsSuppressedIntoWhatTheChangeThrew() = runTest {
        val context = commandContext()
        val timeout = assertFailsWith<TimeoutCancellationException> { withTimeout(1) { awaitCancellation() } }
        val delivery = FailingDelivery().apply {
            failures = 1
            failure = timeout
        }
        val executor = with(delivery) { executorOver(context) }
        val changeFailure = assertFailsWith<AssertionError> { executor.execute(Invocation(context.breaking(), NoInput)) }
        assertEquals(listOf<Throwable>(timeout), changeFailure.suppressed.toList())
    }

    @Test
    fun aFailedDeliveryOfAChangeThatWasMadeIsReportedRatherThanThrown() = runTest {
        val context = commandContext()
        val delivery = FailingDelivery().apply { failures = 1 }
        val executor = with(delivery) { executorOver(context) }
        assertIs<CommandOutcome.Success>(executor.execute(Invocation(CreateScene, CreateScene.Input("a"))))
        assertEquals("create_scene", executor.history.value.nextUndoCommandName)
        assertEquals(listOf("Not delivered."), delivery.reported.map { it.message })
        executor.execute(Invocation(CreateScene, CreateScene.Input("b")))
        assertEquals<List<List<SceneChange>>>(listOf(listOf(SceneChange.Written("b", isNew = true))), delivery.delivered)
        delivery.failures = 1
        delivery.failure = CancellationException("Stopped.")
        assertIs<CommandOutcome.Success>(executor.execute(Invocation(CreateScene, CreateScene.Input("c"))))
        assertEquals(1, delivery.reported.size)
    }

    @Test
    fun theUsersUndoWhoseSceneIsNotDeliveredStillTellsWhatItBroughtBack() = runTest {
        val context = commandContext()
        val wall = SceneActorEntry("Wall", """{"body":{"position":{"x":1.0,"y":2.0}}}""", "wall")
        @OptIn(EditorMutation::class)
        context.scenes.write("main", SceneDocument.format(listOf(wall)))
        val delivery = FailingDelivery()
        val executor = with(delivery) { executorOver(context) }
        val broughtBack = mutableListOf<ActorsBroughtBack>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { executor.broughtBack.collect(broughtBack::add) }
        executor.execute(Invocation(RemoveActor, RemoveActor.Input("main", "wall")))
        delivery.failures = 1
        executor.undo()
        runCurrent()
        assertEquals(listOf("Not delivered."), delivery.reported.map { it.message })
        assertEquals(listOf(ActorsBroughtBack("main", listOf(wall))), broughtBack)
    }

    @Test
    fun cancellationIsNotARejection() = runTest {
        val (executor, _) = executor()
        val cancelled = command("cancelled") { throw CancellationException("Stopped.") }
        assertFailsWith<CancellationException> { executor.execute(Invocation(cancelled, NoInput)) }
        assertIs<CommandOutcome.Success>(executor.execute(Invocation(CreateActorType, ActorTypeDefinition("Ball"))))
    }

    /**
     * Waits for [gate], then writes the Scene called [name], however its caller is doing meanwhile.
     */
    private fun waiting(name: String, gate: CompletableDeferred<Unit>) = object : WriteCommand<NoInput> {
        override val name = name
        override val description = name
        override val inputSerializer = NoInput.serializer()

        override fun validate(context: CommandContext, input: NoInput): Rejection? = null

        override fun retainedBytes(input: NoInput): Long = 0

        @OptIn(EditorMutation::class)
        override suspend fun apply(context: CommandContext, input: NoInput): Applied {
            gate.await()
            context.scenes.write(name, "[]")
            return Applied(inverse = Invocation(command("unwrite_$name") { Applied(inverse = null) }, NoInput))
        }
    }

    private val closed = Rejection(CommandProblem.PROJECT_CLOSED)

    @Test
    fun aCompositeCommandCancelledMidwayIsStillMadeWhole() = runTest {
        val (executor, context) = executor()
        val gate = CompletableDeferred<Unit>()
        val composite = CompositeCommand.Input(listOf(Invocation(waiting("first", gate), NoInput), Invocation(CreateScene, CreateScene.Input("second"))))
        val caller = launch { executor.execute(Invocation(CompositeCommand, composite)) }
        runCurrent()
        caller.cancel()
        gate.complete(Unit)
        advanceUntilIdle()
        assertTrue(caller.isCancelled)
        assertEquals("[]", context.scenes.read("first"))
        assertEquals("[]", context.scenes.read("second"))
        assertEquals(1, executor.history.value.undoable.size)
    }

    @Test
    fun closingRefusesNewChangesAndWaitsForTheRunningOne() = runTest {
        val (executor, context) = executor()
        val gate = CompletableDeferred<Unit>()
        executor.dispatch(Invocation(waiting("first", gate), NoInput))
        var isIdle = false
        launch {
            executor.closeAndAwaitIdle()
            isIdle = true
        }
        runCurrent()
        assertFalse(isIdle)
        val late = Invocation(CreateScene, CreateScene.Input("late"))
        assertEquals(closed, executor.validate(late))
        assertEquals(closed, executor.dispatchIfValid(late))
        executor.dispatch(late)
        executor.undo()
        assertEquals(listOf(closed, closed), rejections)
        gate.complete(Unit)
        runCurrent()
        assertTrue(isIdle)
        assertEquals("[]", context.scenes.read("first"))
        assertNull(context.scenes.read("late"))
        assertEquals(listOf("unwrite_first"), executor.history.value.undoable.map { it.revert.commandName })
    }

    @Test
    fun aChangeQueuedBehindTheLockBeforeClosingIsStillApplied() = runTest {
        val (executor, context) = executor()
        val gate = CompletableDeferred<Unit>()
        executor.dispatch(Invocation(waiting("first", gate), NoInput))
        executor.dispatch(Invocation(CreateScene, CreateScene.Input("second")))
        var isIdle = false
        launch {
            executor.closeAndAwaitIdle()
            isIdle = true
        }
        runCurrent()
        assertNull(context.scenes.read("second"))
        gate.complete(Unit)
        runCurrent()
        assertTrue(isIdle)
        assertEquals("[]", context.scenes.read("first"))
        assertEquals("[]", context.scenes.read("second"))
        assertEquals(emptyList(), rejections)
    }

    @Test
    fun aToolCallAfterClosingIsRejected() = runTest {
        val (executor, context) = executor()
        executor.closeAndAwaitIdle()
        assertEquals(CommandOutcome.Rejected(closed), executor.call("create_scene", buildJsonObject { put("scene", "a") }))
        assertNull(context.scenes.read("a"))
        assertIs<CommandOutcome.Success>(executor.call("read_console", buildJsonObject { }))
    }

    @Test
    fun aWriteMadeBeforeItsTurnWasStoppedShowsAsMade() = runTest {
        val context = commandContext()
        val gate = CompletableDeferred<Unit>()
        val write = waiting("first", gate)
        val executor = CommandExecutor(context = context, scope = testScope(), registry = CommandRegistry(listOf(write)))
        val caller = launch { executor.call("first", buildJsonObject { }) }
        runCurrent()
        caller.cancel()
        gate.complete(Unit)
        advanceUntilIdle()
        assertTrue(caller.isCancelled)
        val step = executor.aiSteps.value.single()
        assertFalse(step.isRunning)
        assertNull(step.rejection)
        assertEquals("[]", context.scenes.read("first"))
    }

    private fun TestScope.executorOver(context: CommandContext) = CommandExecutor(context = context, scope = testScope(), onRejected = { rejections += it })

    private val placed = SceneActorEntry("Ball", SceneDocument.blockBuiltState(10f, 20f, 30f, 30f), "i0")

    @OptIn(EditorMutation::class)
    private fun CommandContext.withLevel() = apply { scenes.write("level", SceneDocument.format(listOf(placed))) }

    private fun moveTo(x: Float) = Invocation(SetActorValues, SetActorValues.Input("level", "i0", x = x))

    private fun resizeTo(width: Float) = Invocation(SetActorValues, SetActorValues.Input("level", "i0", width = width))

    private fun editBlock(x: Float) = Invocation(EditBlock, EditBlock.Input("Ball", 0, 0, BlockDefinition.SetVelocity(NumberValue.Fixed(x), NumberValue.Fixed(1f))))

    private fun changedOutside(name: String) = CommandOutcome.Rejected(Rejection(CommandProblem.CHANGED_OUTSIDE, name))

    @Test
    fun anOutsideChangeDropsTheStepsOfThatType() = runTest {
        val repository = FakeBlockTypeRepository(listOf(ball))
        val context = commandContext(blockTypes = blockTypesController(repository = repository))
        val executor = executorOver(context)
        executor.execute(editBlock(2f))
        val reordered = ball.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Stop(), BlockDefinition.SetVelocity(NumberValue.Fixed(2f), NumberValue.Fixed(1f))))))
        repository.stored["Ball"] = reordered
        context.blockTypes!!.reload()
        assertEquals(changedOutside("Ball"), executor.step(isUndo = true))
        assertTrue(executor.history.value.undoable.isEmpty())
        assertEquals(reordered, context.blockTypes["Ball"])
    }

    @Test
    fun aDroppedStepTakesTheOlderStepsOfItsTypeWithIt() = runTest {
        val wall = ActorTypeDefinition("Wall")
        val repository = FakeBlockTypeRepository(listOf(ball, wall))
        val context = commandContext(blockTypes = blockTypesController(repository = repository))
        val executor = executorOver(context)
        executor.execute(width(10f))
        executor.execute(Invocation(SetAppearance, SetAppearance.Input("Wall", width = 20f)))
        executor.execute(editBlock(2f))
        executor.execute(Invocation(SetAppearance, SetAppearance.Input("Ball", height = 5f)))
        repository.stored["Ball"] = ball.copy(width = 500f)
        context.blockTypes!!.reload()
        assertEquals(changedOutside("Ball"), executor.step(isUndo = true))
        assertEquals(listOf("set_appearance"), executor.history.value.undoable.map { it.commandName })
        assertIs<CommandOutcome.Success>(executor.step(isUndo = true))
        assertEquals(wall, context.blockTypes["Wall"])
    }

    @Test
    fun anUnchangedReloadKeepsUndoWorking() = runTest {
        val repository = FakeBlockTypeRepository(listOf(ball))
        val context = commandContext(blockTypes = blockTypesController(repository = repository))
        val executor = executorOver(context)
        executor.execute(editBlock(2f))
        repository.stored["Ball"] = (context.blockTypes!!.actorType("Ball")!!).copy()
        context.blockTypes.reload()
        assertIs<CommandOutcome.Success>(executor.step(isUndo = true))
        assertEquals(ball, context.blockTypes["Ball"])
    }

    @Test
    fun anOutsideChangeToAnotherTypeKeepsTheStep() = runTest {
        val wall = ActorTypeDefinition("Wall")
        val repository = FakeBlockTypeRepository(listOf(ball, wall))
        val context = commandContext(blockTypes = blockTypesController(repository = repository))
        val executor = executorOver(context)
        executor.execute(editBlock(2f))
        repository.stored["Wall"] = wall.copy(width = 500f)
        context.blockTypes!!.reload()
        assertIs<CommandOutcome.Success>(executor.step(isUndo = true))
        assertEquals(ball, context.blockTypes["Ball"])
    }

    @Test
    fun aSceneChangedOutsideDropsItsSteps() = runTest {
        val context = commandContext(ball).withLevel()
        val executor = executorOver(context)
        executor.execute(moveTo(50f))
        val file = context.scenes.fileOf("level")
        file.writeText(SceneDocument.format(listOf(placed, placed)))
        file.setLastModified(file.lastModified() + 10_000)
        assertEquals(changedOutside("level"), executor.step(isUndo = true))
        assertTrue(executor.history.value.undoable.isEmpty())
        assertEquals(2, context.scenes.actors("level")!!.size)
    }

    @Test
    fun ownChangesDontInvalidateEarlierSteps() = runTest {
        val context = commandContext(ball).withLevel()
        val executor = executorOver(context)
        listOf(width(10f), moveTo(50f), Invocation(SetAppearance, SetAppearance.Input("Ball", height = 5f)), resizeTo(60f), editBlock(2f)).forEach {
            assertIs<CommandOutcome.Success>(executor.execute(it))
        }
        val changed = context.blockTypes!!["Ball"] to context.scenes.read("level")
        repeat(5) { assertIs<CommandOutcome.Success>(executor.step(isUndo = true)) }
        assertEquals(ball to SceneDocument.format(listOf(placed)), context.blockTypes["Ball"] to context.scenes.read("level"))
        repeat(5) { assertIs<CommandOutcome.Success>(executor.step(isUndo = false)) }
        assertEquals(changed, context.blockTypes["Ball"] to context.scenes.read("level"))
    }

    @Test
    fun aReloadOfCreatorsOwnSaveKeepsUndoWorking() = runTest {
        val root = testDirectory()
        File(root, BlockTypeStore.SETTINGS_FILE).apply { parentFile.mkdirs() }.writeText("""{ "packageName": "com.example.game" }""")
        val context = commandContext(rootDirectory = root, blockTypes = blockTypesController(repository = BlockTypeStore.open(root)!!))
        val executor = executorOver(context)
        val changes = listOf(
            Invocation(CreateActorType, ball),
            editBlock(2f),
            Invocation(SetAppearance, SetAppearance.Input("Ball", width = 12f, color = 0xFF112233)),
            Invocation(AddProperty, AddProperty.Input("Ball", PropertyDefinition.Number("hits", 3f))),
            Invocation(AddEvent, AddEvent.Input("Ball", EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Kotlin("import kotlin.math.abs\nhits = abs(hits)")))),
        )
        changes.forEach { change ->
            assertIs<CommandOutcome.Success>(executor.execute(change))
            assertTrue(context.blockTypes!!.awaitWrites())
            context.blockTypes.reload()
        }
        repeat(changes.size) { assertIs<CommandOutcome.Success>(executor.step(isUndo = true), "Undo ${it + 1} was rejected: $rejections") }
        assertEquals(emptyList(), context.names())
    }

    @Test
    fun aLockedSceneDoesntDropTheStep() = runTest {
        var failingReads = 0
        val context = commandContext(
            ball,
            sceneReadText = { file ->
                if (failingReads > 0) {
                    failingReads--
                    throw IOException("Locked.")
                }
                file.readText()
            },
        ).withLevel()
        val executor = executorOver(context)
        executor.execute(moveTo(50f))
        val file = context.scenes.fileOf("level")
        file.setLastModified(file.lastModified() + 10_000)
        failingReads = 1
        assertIs<CommandOutcome.Success>(executor.step(isUndo = true))
        assertEquals(0, failingReads)
        assertEquals(SceneDocument.format(listOf(placed)), context.scenes.read("level"))
    }

    private val gate = CompletableDeferred<Unit>()

    /**
     * Changes the Ball type, waits for [gate], then makes the Scene `level` hold an Actor of the type `After`.
     */
    private val gatedChange = object : WriteCommand<NoInput> {
        override val name = "gated"
        override val description = "gated"
        override val inputSerializer = NoInput.serializer()

        override fun validate(context: CommandContext, input: NoInput): Rejection? = null

        override fun retainedBytes(input: NoInput): Long = 0

        @OptIn(EditorMutation::class)
        override suspend fun apply(context: CommandContext, input: NoInput): Applied {
            context.blockTypes!!.put(ball.copy(width = 99f))
            gate.await()
            context.scenes.write("level", SceneDocument.format(listOf(SceneActorEntry("After", "{}", "a"))))
            return Applied(inverse = null)
        }
    }

    @OptIn(EditorMutation::class)
    private fun TestScope.gatedExecutor(registry: CommandRegistry = CommandRegistry.editor) = commandContext(ball).apply {
        scenes.write("level", SceneDocument.format(listOf(SceneActorEntry("Before", "{}", "b"))))
    }.let { context ->
        CommandExecutor(context = context, scope = testScope(), registry = registry).also { executor ->
            launch { executor.execute(Invocation(gatedChange, NoInput)) }
            runCurrent()
        }
    }

    @Test
    fun aReadWaitsForAChangeInProgress() = runTest {
        val readLevel = object : ReadCommand<NoInput> {
            override val name = "read_level"
            override val inputSerializer = NoInput.serializer()

            override suspend fun read(context: CommandContext, input: NoInput) = CommandOutcome.Success(JsonPrimitive(context.scenes.read("level")))
        }
        val executor = gatedExecutor(CommandRegistry(listOf(readLevel)))
        var outcome: CommandOutcome? = null
        launch { outcome = executor.call("read_level", buildJsonObject { }) }
        runCurrent()
        assertNull(outcome)
        gate.complete(Unit)
        advanceUntilIdle()
        val result = assertIs<CommandOutcome.Success>(outcome).result.toString()
        assertTrue("After" in result && "Before" !in result, result)
    }

    @Test
    fun readsDontBlockEachOtherAndActionsDontWaitForAChange() = runTest {
        val (executor, _) = executor(ball)
        assertIs<CommandOutcome.Success>(executor.call("read_console", buildJsonObject { }))
        assertIs<CommandOutcome.Success>(executor.call("read_console", buildJsonObject { }))
        val held = gatedExecutor()
        var outcome: CommandOutcome? = null
        launch { outcome = held.call("wait", buildJsonObject { put("milliseconds", 10) }) }
        runCurrent()
        assertIs<CommandOutcome.Success>(outcome)
        gate.complete(Unit)
    }

    @Test
    fun aReadOfCreatorsOwnKnowledgeDoesntWaitForAChange() = runTest {
        val ownKnowledge = object : ReadCommand<NoInput> {
            override val name = "own_knowledge"
            override val description = "own_knowledge"
            override val inputSerializer = NoInput.serializer()
            override val readsProject = false

            override suspend fun read(context: CommandContext, input: NoInput) = CommandOutcome.Success(JsonPrimitive("known"))
        }
        val executor = gatedExecutor(CommandRegistry(listOf(ownKnowledge)))
        var outcome: CommandOutcome? = null
        launch { outcome = executor.call("own_knowledge", JsonObject(emptyMap())) }
        runCurrent()
        assertEquals(CommandOutcome.Success(JsonPrimitive("known")), outcome)
        gate.complete(Unit)
        assertFalse(GetKubrikoApi.readsProject)
    }

    private val spritePath = "drawable/ship.png"

    /**
     * An executor whose project holds a sprite of noise, whose image doesn't compress away.
     */
    private fun TestScope.spriteExecutor(): CommandExecutor {
        val root = testDirectory()
        val noise = Random(1)
        val image = PixelImage(64, 64, IntArray(64 * 64) { noise.nextInt() or 0xFF000000.toInt() })
        val file = File(root, "src/commonMain/composeResources/$spritePath").apply { parentFile.mkdirs(); writeBytes(image.toPng()) }
        val context = commandContext(rootDirectory = root, spriteFiles = SpriteFiles(mapOf(spritePath to file)), audioFiles = AudioFiles()).also { it.spriteFolders.refresh() }
        return CommandExecutor(context = context, scope = testScope(), onRejected = { rejections += it })
    }

    private suspend fun CommandExecutor.flipSprite() = assertIs<CommandOutcome.Success>(execute(Invocation(EditSprite, EditSprite.Input(spritePath, EditSprite.Operation.Flip()))))

    @Test
    fun aSpriteChangedOutsideDropsItsStepsAndNoOthers() = runTest {
        val executor = spriteExecutor()
        val file = executor.context.spriteImageFile(spritePath)
        val page = Invocation(CreatePage, CreatePage.Input("hero", "# Hero\n"))
        assertIs<CommandOutcome.Success>(executor.execute(page))
        executor.flipSprite()
        val redrawn = PixelImage(8, 8).toPng()
        file.writeBytes(redrawn)
        assertEquals(changedOutside("src/commonMain/composeResources/$spritePath"), executor.step(isUndo = true))
        assertContentEquals(redrawn, file.readBytes())
        assertEquals(listOf("create_page"), executor.history.value.undoable.map { it.commandName })
    }

    @Test
    fun theHistoryDropsItsOldestStepsBeyondItsByteBudget() = runTest {
        val executor = spriteExecutor()
        executor.flipSprite()
        val flipBytes = executor.history.value.undoable.single().retainedBytes
        assertTrue(flipBytes > 64 * 64 * 3, "An edit keeps the whole image it replaced.")
        executor.undoHistory.bytes = flipBytes * 7 / 2
        repeat(4) { executor.flipSprite() }
        assertEquals(3, executor.history.value.undoable.size)
        repeat(3) { assertIs<CommandOutcome.Success>(executor.step(isUndo = true)) }
        assertNull(executor.step(isUndo = true))
        val image = PixelImage.of(executor.context.spriteImageFile(spritePath).readBytes())!!
        assertIs<CommandOutcome.Success>(executor.execute(Invocation(SaveSprite, SaveSprite.Input(spritePath, SpriteFrames.of(image, null)))))
        val undoable = executor.history.value.undoable
        assertTrue(undoable.last().retainedBytes > 2 * 64 * 64 * 4, "Saving keeps the frames unpacked, and the image they were cut from.")
        assertEquals("save_sprite", undoable.last().commandName)
        assertTrue(undoable.sumOf { it.retainedBytes } <= executor.undoHistory.bytes)
    }

    @Test
    fun theNewestStepIsKeptHoweverLarge() = runTest {
        val executor = spriteExecutor()
        executor.undoHistory.bytes = 1
        repeat(2) { executor.flipSprite() }
        assertEquals(1, executor.history.value.undoable.size)
        assertIs<CommandOutcome.Success>(executor.step(isUndo = true))
        assertEquals(1, executor.history.value.redoable.size)
    }

    @Test
    fun undoingAStepWhoseCommandFindsNothingToChangeKeepsItRedoable() = runTest {
        var value = 0
        val setValue = object : WriteCommand<Int> {
            override val name = "set_value"
            override val description = "Sets the value."
            override val inputSerializer = Int.serializer()

            override fun validate(context: CommandContext, input: Int): Rejection? = null

            override fun retainedBytes(input: Int): Long = 0

            override suspend fun apply(context: CommandContext, input: Int): Applied {
                if (value == input) return Applied(inverse = null, isUnchanged = true)
                val previous = value
                value = input
                return Applied(inverse = Invocation(this, previous))
            }
        }
        val (executor, _) = executor()
        assertIs<CommandOutcome.Success>(executor.execute(Invocation(setValue, 1)))
        value = 0
        assertIs<CommandOutcome.Success>(executor.step(isUndo = true))
        assertEquals(1, executor.history.value.redoable.size)
        assertIs<CommandOutcome.Success>(executor.step(isUndo = false))
        assertEquals(1, value)
        assertEquals(1, executor.history.value.undoable.size)
    }

    @Test
    fun steppingKeepsTheHistoryWithinItsByteBudget() = runTest {
        val growing = object : WriteCommand<Int> {
            override val name = "grow"
            override val description = "Holds more once stepped."
            override val inputSerializer = Int.serializer()

            override fun retainedBytes(input: Int): Long = input.toLong()

            override fun validate(context: CommandContext, input: Int): Rejection? = null

            override suspend fun apply(context: CommandContext, input: Int) = Applied(inverse = Invocation(this, 100))
        }
        val (executor, _) = executor()
        executor.undoHistory.bytes = 350
        repeat(3) { assertIs<CommandOutcome.Success>(executor.execute(Invocation(growing, 1))) }
        assertEquals(3, executor.history.value.undoable.size)
        repeat(3) { assertIs<CommandOutcome.Success>(executor.step(isUndo = true)) }
        val history = executor.history.value
        assertEquals(1, history.redoable.size)
        assertTrue((history.undoable + history.redoable).sumOf { it.retainedBytes } <= executor.undoHistory.bytes)
    }

    @Test
    fun aStepKeepsTheNameOfItsChangeHoweverOftenItIsStepped() = runTest {
        val (executor, _) = executor(ball)
        executor.execute(Invocation(AddBlock, AddBlock.Input("Ball", 0, BlockDefinition.Stop())))
        repeat(2) {
            executor.undo()
            assertEquals("add_block", executor.history.value.nextRedoCommandName)
            executor.redo()
            assertEquals("add_block", executor.history.value.nextUndoCommandName)
        }
        assertEquals(setOf("add_block"), executor.changeLog.since(0).mapTo(HashSet()) { it.commandName })
        assertEquals(emptyList(), rejections)
    }
}
