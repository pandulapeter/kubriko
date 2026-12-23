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
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.ScreenTextDefinition
import com.pandulapeter.kubrikoCreator.commands.actorTypes.AddBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditParameter
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditProperty
import com.pandulapeter.kubrikoCreator.commands.actorTypes.InsertEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.MoveBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.MoveEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.MoveState
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveBlock
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RemoveEvent
import com.pandulapeter.kubrikoCreator.commands.actorTypes.RenameActorType
import com.pandulapeter.kubrikoCreator.commands.actorTypes.ReplaceBlocks
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetEventKey
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetLocalValue
import com.pandulapeter.kubrikoCreator.commands.managerTypes.AddText
import com.pandulapeter.kubrikoCreator.commands.managerTypes.EditText
import com.pandulapeter.kubrikoCreator.commands.managerTypes.RemoveText
import com.pandulapeter.kubrikoCreator.foundation.FieldEdits
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Changes the user asks for while an AI's change holds the change lock, which are about what was shown then.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AskedTest {
    private val a = BlockDefinition.Log("a")
    private val b = BlockDefinition.Log("b")
    private val c = BlockDefinition.Log("c")
    private val new = BlockDefinition.Log("new")
    private val stop = BlockDefinition.Stop()

    private fun everyFrame(vararg blocks: BlockDefinition) = EventDefinition(EventType.EVERY_FRAME, blocks = blocks.toList())

    private fun key(key: KeyChoice, vararg blocks: BlockDefinition) = EventDefinition(EventType.KEY_PRESSED, key = key, blocks = blocks.toList())

    private fun ball(vararg events: EventDefinition) = ActorTypeDefinition("Ball", events = events.toList())

    private val refused = mutableListOf<AskedAndRefused>()

    /**
     * What is left of [shown] once [ahead] and then what the user asked for in the meantime ([queued]) had their turns, each found
     * valid when it was asked for, with why some weren't made in [refused].
     */
    private fun after(shown: BlockTypeDefinition, ahead: List<Invocation<*>>, vararg queued: Invocation<*>, name: String = shown.name): BlockTypeDefinition {
        lateinit var result: BlockTypeDefinition
        refused.clear()
        runTest {
            val context = commandContext(shown)
            val executor = CommandExecutor(context, testScope())
            val gate = CompletableDeferred<Unit>()
            executor.dispatch(gatedChange(gate))
            ahead.forEach { testScope().launch { assertNull((executor.execute(it) as? CommandOutcome.Rejected)?.rejection) } }
            runCurrent()
            val asked = Asked(context.blockTypes!!.get(shown.name)!!) { refused += it }
            queued.forEach { assertNull(executor.dispatchIfValid(it.copy(asked = asked))) }
            assertEquals(shown, context.blockTypes!!.get(shown.name), "nothing is made before the change ahead")
            gate.complete(Unit)
            runCurrent()
            result = context.blockTypes!!.get(name)!!
        }
        return result
    }

    private fun assertGone(count: Int = 1) = assertEquals(List(count) { Rejection(CommandProblem.CHANGED_MEANWHILE, "Ball") }, refused.map { it.rejection })

    private fun assertNoneRefused() = assertEquals(emptyList(), refused.map { it.rejection })

    private fun adding(block: BlockDefinition, index: Int? = null, event: Int = 0) = Invocation(AddBlock, AddBlock.Input("Ball", event, block, index))

    private fun removing(index: Int, event: Int = 0) = Invocation(RemoveBlock, RemoveBlock.Input("Ball", event, index))

    private fun editing(index: Int, block: BlockDefinition, event: Int = 0) = Invocation(EditBlock, EditBlock.Input("Ball", event, index, block))

    @Test
    fun theBlocksAskedForAreRemovedWhereverTheyAreByThen() {
        val run = Invocation(ReplaceBlocks, ReplaceBlocks.Input("Ball", 0, index = 1, count = 2))
        assertEquals<BlockTypeDefinition>(ball(everyFrame(new, a)), after(ball(everyFrame(a, b, c)), listOf(adding(new, 0)), run))
        assertEquals<BlockTypeDefinition>(ball(everyFrame(new, b, c)), after(ball(everyFrame(a, b, c)), listOf(adding(new, 0)), removing(0)))
        assertNoneRefused()
    }

    @Test
    fun whatIsGoneIsNotTakenFromTheBlockInItsPlace() {
        assertEquals<BlockTypeDefinition>(ball(everyFrame(b)), after(ball(everyFrame(a, b)), listOf(removing(0)), removing(0), editing(0, new)))
        assertGone(2)
        assertEquals<BlockTypeDefinition>(ball(everyFrame(stop)), after(ball(everyFrame(stop, stop)), listOf(removing(0)), removing(0)), "though it is equal")
        assertGone()
    }

    @Test
    fun aRunSomethingWasPutIntoIsLeftAlone() {
        val run = Invocation(ReplaceBlocks, ReplaceBlocks.Input("Ball", 0, index = 0, count = 2))
        assertEquals<BlockTypeDefinition>(ball(everyFrame(a, new, b)), after(ball(everyFrame(a, b)), listOf(adding(new, 1)), run))
        assertGone()
    }

    @Test
    fun everythingTypedIsKeptWhateverItReadsAsOnTheWay() {
        val typed = listOf("ab", "a", "abc").map { editing(1, BlockDefinition.Log(it)) }.toTypedArray()
        assertEquals<BlockTypeDefinition>(ball(everyFrame(a, BlockDefinition.Log("abc"))), after(ball(everyFrame(a, b)), emptyList(), *typed))
        assertEquals<BlockTypeDefinition>(ball(everyFrame(a, a, BlockDefinition.Log("abc"))), after(ball(everyFrame(a, b)), listOf(adding(a, 0)), *typed))
        assertNoneRefused()
    }

    @Test
    fun anEditKeepsWhatWasChangedBesideIt() {
        fun velocity(x: Float, y: Float) = BlockDefinition.SetVelocity(NumberValue.Fixed(x), NumberValue.Fixed(y))
        assertEquals<BlockTypeDefinition>(ball(everyFrame(velocity(5f, 9f))), after(ball(everyFrame(velocity(1f, 2f))), listOf(editing(0, velocity(1f, 9f))), editing(0, velocity(5f, 2f))))
        assertNoneRefused()
        assertEquals<BlockTypeDefinition>(ball(everyFrame(stop)), after(ball(everyFrame(a)), listOf(editing(0, stop)), editing(0, b)), "it is another kind of Block now")
        assertGone()
    }

    @Test
    fun aChangeOfAnEventFollowsItPastOthersHappeningOnTheSame() {
        val shown = ball(everyFrame(a), everyFrame(b))
        val removal = Invocation(RemoveEvent, RemoveEvent.Input("Ball", 1))
        assertEquals<BlockTypeDefinition>(ball(everyFrame(a)), after(shown, listOf(Invocation(MoveEvent, MoveEvent.Input("Ball", 1, 0))), removal))
        assertEquals<BlockTypeDefinition>(ball(everyFrame(b, new)), after(shown, listOf(Invocation(RemoveEvent, RemoveEvent.Input("Ball", 0))), adding(new, event = 1)))
        assertNoneRefused()
        assertEquals<BlockTypeDefinition>(ball(everyFrame(b)), after(shown, listOf(Invocation(RemoveEvent, RemoveEvent.Input("Ball", 0))), adding(new, event = 0)))
        assertGone()
    }

    @Test
    fun anEventChangedWhereItStandsIsStillTheSame() {
        val setKey = Invocation(SetEventKey, SetEventKey.Input("Ball", 0, KeyChoice("C")))
        assertEquals<BlockTypeDefinition>(ball(key(KeyChoice("C"), new)), after(ball(key(KeyChoice.A)), emptyList(), setKey, adding(new)))
        assertNoneRefused()
    }

    @Test
    fun theEndIsTheEndAsItIsThen() {
        val pasted = Invocation(ReplaceBlocks, ReplaceBlocks.Input("Ball", 0, index = 1, blocks = listOf(BlockDefinition.If(), BlockDefinition.End)))
        assertEquals<BlockTypeDefinition>(ball(everyFrame(a, new, BlockDefinition.If(), BlockDefinition.End)), after(ball(everyFrame(a)), listOf(adding(new)), pasted))
        assertNoneRefused()
    }

    @Test
    fun aBlockMovesPastTheOnesItWasToPassAndIntoTheEventItWasToGoTo() {
        val down = Invocation(MoveBlock, MoveBlock.Input("Ball", 0, 0, 1))
        assertEquals<BlockTypeDefinition>(ball(everyFrame(new, b, a, c)), after(ball(everyFrame(a, b, c)), listOf(adding(new, 0)), down))
        val into = Invocation(MoveBlock, MoveBlock.Input("Ball", 0, 0, 1, targetEventIndex = 1))
        val shown = ball(everyFrame(a), key(KeyChoice.A, b))
        assertEquals<BlockTypeDefinition>(ball(everyFrame(new), key(KeyChoice.A, b, a)), after(shown, listOf(adding(new, 0)), into))
        assertEquals<BlockTypeDefinition>(ball(key(KeyChoice.A, b, a), everyFrame()), after(shown, listOf(Invocation(MoveEvent, MoveEvent.Input("Ball", 1, 0))), into))
        assertNoneRefused()
        assertEquals<BlockTypeDefinition>(ball(everyFrame(a)), after(shown, listOf(Invocation(RemoveEvent, RemoveEvent.Input("Ball", 1))), into))
        assertGone()
    }

    @Test
    fun aCopyOfAnEventGoesAfterTheOneItWasMadeOf() {
        val copy = Invocation(InsertEvent, InsertEvent.Input("Ball", 1, everyFrame(a)))
        val ahead = Invocation(InsertEvent, InsertEvent.Input("Ball", 0, everyFrame(new)))
        assertEquals<BlockTypeDefinition>(ball(everyFrame(new), everyFrame(a), everyFrame(a), everyFrame(b)), after(ball(everyFrame(a), everyFrame(b)), listOf(ahead), copy))
        assertNoneRefused()
    }

    @Test
    fun aChangeFollowsATypeThatWasRenamed() {
        val rename = Invocation(RenameActorType, RenameActorType.Input("Ball", "Puck"))
        assertEquals<BlockTypeDefinition>(ball(everyFrame(b)).copy(name = "Puck"), after(ball(everyFrame(a, b)), listOf(rename), removing(0), name = "Puck"))
        assertNoneRefused()
    }

    @Test
    fun aLocalValueKeepsWhatWasChangedBesideIt() {
        fun event(vararg locals: PropertyDefinition) = everyFrame().copy(locals = locals.toList())
        val rename = Invocation(SetLocalValue, SetLocalValue.Input("Ball", 1, "speed", PropertyDefinition.Number("pace", 1f)))
        val ahead = Invocation(SetLocalValue, SetLocalValue.Input("Ball", 1, "speed", PropertyDefinition.Number("speed", 7f)))
        val shown = ball(event(), event(PropertyDefinition.Number("speed", 1f)))
        assertEquals<BlockTypeDefinition>(ball(event(), event(PropertyDefinition.Number("pace", 7f))), after(shown, listOf(ahead), rename))
        assertNoneRefused()
    }

    @Test
    fun aChangeOfATextFollowsIt() {
        fun hud(vararg texts: ScreenTextDefinition) = ManagerTypeDefinition("Hud", texts = texts.toList())
        val score = ScreenTextDefinition("Score")
        val lives = ScreenTextDefinition("Lives")
        val ahead = listOf(Invocation(AddText, AddText.Input("Hud", score, index = 0)), Invocation(EditText, EditText.Input("Hud", 1, score.copy(size = 40f))))
        val edit = Invocation(EditText, EditText.Input("Hud", 0, ScreenTextDefinition("Points")))
        assertEquals<BlockTypeDefinition>(hud(score, ScreenTextDefinition("Points", size = 40f), lives), after(hud(score, lives), ahead, edit))
        assertNoneRefused()
        val removal = Invocation(RemoveText, RemoveText.Input("Hud", 0))
        assertEquals<BlockTypeDefinition>(hud(lives), after(hud(score, lives), listOf(removal), removal, edit))
        assertEquals(List(2) { Rejection(CommandProblem.CHANGED_MEANWHILE, "Hud") }, refused.map { it.rejection })
    }

    @Test
    fun aStateMovesPastTheOnesItWasShownNextTo() {
        fun states(vararg states: String) = ActorTypeDefinition("Ball", states = states.toList())
        val move = Invocation(MoveState, MoveState.Input("Ball", "stuck", 1))
        val ahead = Invocation(MoveState, MoveState.Input("Ball", "flying", 0))
        assertEquals<BlockTypeDefinition>(states("stuck", "flying", "idle"), after(states("idle", "flying", "stuck"), listOf(ahead), move))
        assertNoneRefused()
    }

    @Test
    fun aRefusalNamesTheChangeAndWhoCameFirst() = runTest {
        suspend fun changedBy(first: suspend (CommandExecutor) -> Unit): ChangeRecord? {
            val context = commandContext(ball(everyFrame(a, b)))
            val executor = CommandExecutor(context, testScope())
            executor.execute(adding(c))
            val gate = CompletableDeferred<Unit>()
            executor.dispatch(gatedChange(gate))
            testScope().launch { first(executor) }
            runCurrent()
            refused.clear()
            // The last Block, which each of the changes ahead takes away.
            executor.dispatch(removing(2).copy(asked = Asked(context.blockTypes!!.get("Ball")!!) { refused += it }))
            gate.complete(Unit)
            runCurrent()
            assertEquals(RemoveBlock.name, refused.single().commandName)
            assertGone()
            return refused.single().changedBy
        }
        val byAi = changedBy { it.call(RemoveBlock.name, buildJsonObject { put("actorType", "Ball"); put("eventIndex", 0); put("blockIndex", 2) }) }
        assertEquals(true, byAi?.isByAi)
        assertNotNull(changedBy { it.undo() }?.step)
        assertNull(changedBy { it.execute(removing(2)) }, "the user did it")
    }

    @Test
    fun aRedoFindsWhatItsUndoLeftWhateverWasShown() = runTest {
        val context = commandContext(ball(everyFrame(a, b)))
        val executor = CommandExecutor(context, testScope())
        executor.dispatch(removing(0).copy(asked = Asked(context.blockTypes!!.get("Ball")!!)))
        executor.undo()
        assertNull(executor.history.value.redoable.single().reapply.asked)
        executor.redo()
        assertEquals(listOf(everyFrame(b)), context.blockTypes!!.get("Ball")!!.events)
    }

    @Test
    fun aFieldWaitsForItsChangeUntilItIsMadeOrRefused() = listOf(false, true).forEach { isRefused ->
        runTest {
            val executor = CommandExecutor(commandContext(ball(everyFrame(a))), testScope())
            val gate = CompletableDeferred<Unit>()
            val field = FieldEdits()
            val outcomes = mutableListOf<Boolean>()
            backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { field.collectOutcomes { outcomes += it } }
            executor.dispatch(gatedChange(gate, ball(if (isRefused) everyFrame() else everyFrame(a))))
            field.asking { executor.dispatch(Invocation(EditBlock, EditBlock.Input("Ball", 0, 0, new))) }
            runCurrent()
            assertTrue(field.isWaiting)
            gate.complete(Unit)
            runCurrent()
            assertFalse(field.isWaiting)
            assertEquals(listOf(isRefused), outcomes)
        }
    }

    @Test
    fun aPropertyAndAParameterKeepWhatWasChangedBesideThem() {
        fun type(name: String, speed: PropertyDefinition, power: PropertyDefinition) =
            ActorTypeDefinition(name, properties = listOf(speed), events = listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "hit", parameters = listOf(power))))
        val speed = PropertyDefinition.TextList("speed", listOf("a", "b"))
        val power = PropertyDefinition.Number("power", 1f)
        val left = after(
            type("Ball", speed, power),
            listOf(
                Invocation(EditProperty, EditProperty.Input("Ball", "speed", speed.copy(initialValue = listOf("x", "b")))),
                Invocation(EditParameter, EditParameter.Input("Ball", "hit", "power", power.copy(initialValue = 5f))),
                Invocation(RenameActorType, RenameActorType.Input("Ball", "Puck")),
            ),
            Invocation(EditProperty, EditProperty.Input("Ball", "speed", speed.copy(initialValue = listOf("a", "y")))),
            Invocation(EditParameter, EditParameter.Input("Ball", "hit", "power", power.copy(name = "force"))),
            name = "Puck",
        )
        assertEquals<BlockTypeDefinition>(type("Puck", speed.copy(initialValue = listOf("x", "y")), power.copy(name = "force", initialValue = 5f)), left)
        assertNoneRefused()
    }

    private val added = BlockDefinition.AddActor(x = NumberValue.Fixed(1f), isRelative = true)

    /**
     * What is left of the Event of [shown] at the end once an AI made [byAi] and then what the user asked for meanwhile
     * ([queued], each of its own field) had their turns.
     */
    private fun afterAi(shown: ActorTypeDefinition, byAi: EditBlock.Input, vararg queued: Pair<Any?, Invocation<*>>): EventDefinition {
        lateinit var result: BlockTypeDefinition
        refused.clear()
        runTest {
            val context = commandContext(shown)
            val executor = CommandExecutor(context, testScope())
            val gate = CompletableDeferred<Unit>()
            executor.dispatch(gatedChange(gate))
            testScope().launch { executor.call(EditBlock.name, Json.encodeToJsonElement(EditBlock.inputSerializer, byAi).jsonObject) }
            runCurrent()
            queued.forEach { (field, edit) -> executor.dispatch(edit.copy(asked = Asked(context.blockTypes!!.get("Ball")!!, field) { refused += it })) }
            gate.complete(Unit)
            runCurrent()
            result = context.blockTypes!!.get("Ball")!!
        }
        return result.events.last()
    }

    private fun afterAnAiChangedAnotherEvent(block: BlockDefinition, vararg queued: Pair<Any?, Invocation<*>>) =
        afterAi(ball(key(KeyChoice.A, a), everyFrame(block)), EditBlock.Input("Ball", 0, 0, b), *queued)

    private fun moved(x: Float = 1f, isRelative: Boolean = true) = editing(0, added.copy(x = NumberValue.Fixed(x), isRelative = isRelative), event = 1)

    @Test
    fun theUsersOwnChangesOfFieldsThatBelongTogetherGoTogetherWhateverAnAiChangedElsewhere() {
        assertEquals(everyFrame(added.copy(x = NumberValue.Fixed(9f), isRelative = false)), afterAnAiChangedAnotherEvent(added, null to moved(isRelative = false), "x" to moved(x = 9f)))
        assertNoneRefused()
    }

    @Test
    fun whatIsTypedBackToWhatWasShownIsPutBackAndNothingElse() {
        val typed = arrayOf(null to moved(isRelative = false), "x" to moved(x = 12f), "x" to moved(x = 123f), "x" to moved())
        assertEquals(everyFrame(added.copy(isRelative = false)), afterAnAiChangedAnotherEvent(added, *typed))
        assertNoneRefused()
    }

    @Test
    fun choosingWhatIsShownAlreadyTakesNoOtherChoiceBack() {
        assertEquals(everyFrame(added.copy(isRelative = false)), afterAnAiChangedAnotherEvent(added, null to moved(isRelative = false), null to moved()))
        assertNoneRefused()
    }

    @Test
    fun everyItemAddedToAListIsKept() = runTest {
        val names = PropertyDefinition.TextList("names", listOf("a"))
        val context = commandContext(ball(everyFrame(a)).copy(properties = listOf(names)))
        val executor = CommandExecutor(context, testScope())
        val gate = CompletableDeferred<Unit>()
        executor.dispatch(gatedChange(gate))
        testScope().launch { executor.call(EditBlock.name, Json.encodeToJsonElement(EditBlock.inputSerializer, EditBlock.Input("Ball", 0, 0, b)).jsonObject) }
        runCurrent()
        val asked = Asked(context.blockTypes!!.get("Ball")!!) { refused += it }
        val lists = listOf(listOf("a", "b"), listOf("a", "b", "c"), listOf("b", "c"))
        lists.forEach { executor.dispatch(Invocation(EditProperty, EditProperty.Input("Ball", "names", names.copy(initialValue = it)), asked = asked)) }
        gate.complete(Unit)
        runCurrent()
        assertNoneRefused()
        assertEquals(listOf<PropertyDefinition>(names.copy(initialValue = listOf("b", "c"))), context.blockTypes!!.get("Ball")!!.properties)
    }

    @Test
    fun whatIsAskedForOnceSomeOfItShowsIsAboutTheRestToo() = runTest {
        val context = commandContext(ball(everyFrame(added)))
        val executor = CommandExecutor(context, testScope())
        fun ask(block: BlockDefinition) = executor.dispatch(editing(0, block).copy(asked = Asked(context.blockTypes!!.get("Ball")!!) { refused += it }))
        val gates = List(2) { CompletableDeferred<Unit>() }
        executor.dispatch(gatedChange(gates[0]))
        ask(added.copy(y = NumberValue.Fixed(3f)))
        executor.dispatch(gatedChange(gates[1]))
        ask(added.copy(isRelative = false))
        gates[0].complete(Unit)
        runCurrent()
        assertEquals(listOf(everyFrame(added.copy(y = NumberValue.Fixed(3f)))), context.blockTypes!!.get("Ball")!!.events)
        ask(added.copy(y = NumberValue.Fixed(3f), x = NumberValue.Fixed(9f)))
        gates[1].complete(Unit)
        runCurrent()
        assertNoneRefused()
        assertEquals(listOf(everyFrame(added.copy(y = NumberValue.Fixed(3f), x = NumberValue.Fixed(9f), isRelative = false))), context.blockTypes!!.get("Ball")!!.events)
    }

    @Test
    fun aFieldMeantForWhatAnAiChangedIsRefused() {
        val byAi = EditBlock.Input("Ball", 0, 0, added.copy(isRelative = false))
        assertEquals(everyFrame(added.copy(isRelative = false)), afterAi(ball(everyFrame(added)), byAi, "x" to editing(0, added.copy(x = NumberValue.Fixed(9f)))))
        assertEquals(listOf(Rejection(CommandProblem.CHANGED_BESIDE, "Ball")), refused.map { it.rejection })
    }
}
