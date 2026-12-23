/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class RoutineCodeTest {
    private val log = BlockDefinition.Log("Hi")

    private fun generate(definition: ActorTypeDefinition, others: List<ActorTypeDefinition> = emptyList()) =
        ActorTypeCodeGenerator.generateActorType(definition, "com.example.game", actorTypes = listOf(definition) + others, knownActorTypeNames = (listOf(definition) + others).map { it.name })

    private fun guard(vararg blocks: BlockDefinition, state: String = "patrolling", events: List<EventDefinition> = emptyList()) = generate(
        ActorTypeDefinition(
            "Guard",
            states = listOf("patrolling", "resting"),
            properties = listOf(PropertyDefinition.Number("pause", initialValue = 2f)),
            events = events + EventDefinition(EventType.STATE_ROUTINE, state = state, blocks = blocks.toList()),
        ),
    )

    @Test
    fun theBlocksBeforeAWaitRunOnOneFrameAndTheOnesAfterItOnTheFrameItEnds() {
        val code = guard(log, TimeBlock.Wait(NumberValue.Fixed(1.5f)), BlockDefinition.Stop())
        assertContains(
            code,
            """
            |    private var _routineWhilePatrollingWait = 0
            |
            |    private fun routineWhilePatrolling(deltaTimeInMilliseconds: Int) {
            |        val _run = _routineRun
            |        var _waitOvershoot = 0
            |        while (true) {
            |            when (_routineStep) {
            |                0 -> {
            """.trimMargin(),
        )
        assertContains(code, "                    _routineWhilePatrollingWait = (1500 - _waitOvershoot).coerceAtLeast(0)\n                    _waitOvershoot = 0\n                    if (_run != _routineRun || isRemoved) return\n                    _routineStep = 1\n                    return\n")
        assertContains(
            code,
            "                1 -> {\n                    _routineWhilePatrollingWait -= deltaTimeInMilliseconds\n                    if (_routineWhilePatrollingWait > 0) return\n                    _waitOvershoot = -_routineWhilePatrollingWait\n                    velocity = SceneOffset.Zero\n" +
                "                    if (_run != _routineRun || isRemoved) return\n                    _routineStep = -1\n                    return\n                }\n                else -> return\n",
        )
    }

    @Test
    fun aWaitOfAPropertyReadsItAsItStartsWaitingAndOneThatIsntFiniteWaitsForTheNextFrame() {
        assertContains(guard(TimeBlock.Wait(NumberValue.Property("pause"))), "_routineWhilePatrollingWait = (pause * 1000f - _waitOvershoot).toInt().coerceAtLeast(0)\n", message = "Taken off before toInt, so an endlessly negative Property doesn't wrap around.")
        assertContains(guard(TimeBlock.Wait(NumberValue.Fixed(Float.NaN))), "_routineWhilePatrollingWait = 0\n")
        assertContains(guard(TimeBlock.Wait(NumberValue.Fixed(0.0004f))), "_routineWhilePatrollingWait = 0\n")
        assertContains(guard(TimeBlock.Wait(NumberValue.Fixed(-1e10f))), "_routineWhilePatrollingWait = 0\n")
    }

    @Test
    fun aWaitCarriesWhatTheLastWaitOvershotOnTheSameFrame() {
        val code = guard(TimeBlock.RepeatForever, TimeBlock.Wait(NumberValue.Fixed(0.1f)), log, TimeBlock.Wait(NumberValue.Fixed(0f)), BlockDefinition.End)
        assertContains(code, "        val _run = _routineRun\n        var _waitOvershoot = 0\n        var _hasGoneRound0 = false\n", message = "A local, so a Wait reached on a later frame starts whole.")
        assertContains(code, "_routineWhilePatrollingWait = (100 - _waitOvershoot).coerceAtLeast(0)\n                    _waitOvershoot = 0\n")
        assertContains(code, "_routineWhilePatrollingWait = 0\n                    _waitOvershoot = 0\n", message = "A Wait of none starts at none.")
        assertEquals(2, Regex("if \\(_routineWhilePatrollingWait > 0\\) return\n +_waitOvershoot = -_routineWhilePatrollingWait\n").findAll(code).count())
    }

    @Test
    fun aWaitUntilChecksItsConditionOnTheFrameTheRoutineReachesIt() {
        val code = guard(TimeBlock.WaitUntil(ConditionDefinition.InState("resting")), log)
        assertContains(code, "                    _routineStep = 1\n                    continue\n                }\n                1 -> {\n                    if (!(currentState == STATE_RESTING)) return\n")
    }

    @Test
    fun theStatesRoutineRunsAfterTheEveryFrameEventsAndStartsAgainWhenTheStateDoes() {
        val code = guard(TimeBlock.Wait(), events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(log))))
        assertContains(code, "        onEveryFrame(deltaTimeInMilliseconds)\n        if (isRemoved) return\n        when (currentState) {\n            STATE_PATROLLING -> routineWhilePatrolling(deltaTimeInMilliseconds)\n        }\n")
        assertContains(code, "    private var _routineStep = 0\n    private var _routineRun = 0\n")
        assertContains(code, "        currentState = state\n        _routineStep = 0\n        _routineRun++\n")
        assertFalse("if (isRemoved) return\n        if (isRemoved) return" in guard(TimeBlock.Wait()))
    }

    @Test
    fun onlyTheFirstRoutineOfAStateIsGeneratedSinceASecondCouldNeverRun() {
        val code = guard(TimeBlock.Wait(), log, events = listOf(EventDefinition(EventType.STATE_ROUTINE, state = "patrolling", blocks = listOf(TimeBlock.Wait(), BlockDefinition.Stop()))))
        assertEquals(1, Regex("private var _routineWhilePatrollingWait").findAll(code).count())
        assertEquals(1, Regex("val _run = _routineRun").findAll(code).count())
        assertTrue("velocity = SceneOffset.Zero" in code, "The first routine is the one generated.")
        assertFalse("\"Hi\"" in code)
    }

    @Test
    fun aBreakOrContinueInAKotlinBlockEndsItsRunOfBlocksRatherThanGoingBackToItsStep() {
        val code = guard(log, BlockDefinition.Kotlin(code = "if (pause > 1f) continue"), BlockDefinition.Stop(), TimeBlock.Wait(), log)
        assertContains(code, "                0 -> {\n                    do {\n")
        assertContains(code, "                            if (pause > 1f) continue\n")
        assertContains(code, "                        velocity = SceneOffset.Zero\n                    } while (false)\n                    _routineWhilePatrollingWait = (1000 - _waitOvershoot).coerceAtLeast(0)\n")
        assertFalse("do {" in guard(log, TimeBlock.Wait()), "A run without Kotlin stays as it is.")
    }

    @Test
    fun aTypeWithoutRoutinesHasNoneOfTheirMembers() {
        val code = generate(ActorTypeDefinition("Guard", states = listOf("patrolling"), events = listOf(EventDefinition(EventType.STATE_STARTED, state = "patrolling", blocks = listOf(log)))))
        assertFalse("_routine" in code)
        assertFalse("routineWhile" in code)
    }

    @Test
    fun aRoutineOfAStateThatDoesntExistIsNotGenerated() {
        val code = guard(TimeBlock.Wait(), state = "missing")
        assertFalse("routineWhile" in code)
        assertFalse("_routineStep" in code)
    }

    @Test
    fun repeatForeverGoesRoundAtMostOnceAFrame() {
        val code = guard(TimeBlock.RepeatForever, log, BlockDefinition.End)
        assertContains(code, "        var _hasGoneRound0 = false\n")
        assertContains(code, "                    if (_hasGoneRound0) return\n                    _hasGoneRound0 = true\n")
        assertContains(code, "                    _routineStep = 1\n                    continue\n                }\n                2 -> {\n")
    }

    @Test
    fun aRepeatSectionThatTakesTimeCountsItsRoundsInAFieldAndOneThatDoesntRunsInOneFrame() {
        val timed = guard(BlockDefinition.Repeat(NumberValue.Fixed(3f)), TimeBlock.Wait(), BlockDefinition.End)
        assertContains(timed, "    private var _routineWhilePatrollingRepeat0 = 0\n")
        assertContains(timed, "_routineWhilePatrollingRepeat0 = 3\n")
        assertContains(timed, "if (_routineWhilePatrollingRepeat0 <= 0) {\n")
        val instant = guard(BlockDefinition.Repeat(NumberValue.Fixed(3f)), log, BlockDefinition.End, TimeBlock.Wait())
        assertContains(instant, "                    repeat(3) {\n")
        assertFalse("Repeat0" in instant)
    }

    @Test
    fun anIfSectionThatTakesTimeJumpsToItsBranches() {
        val code = guard(BlockDefinition.If(ConditionDefinition.InState("resting")), TimeBlock.Wait(), BlockDefinition.Else, log, BlockDefinition.End, BlockDefinition.Stop())
        assertContains(code, "_routineStep = if (currentState == STATE_RESTING) 1 else 2\n")
    }

    @Test
    fun aBlockThatTakesTimeInAWithActorsSectionBecomesAComment() {
        val code = guard(BlockDefinition.WithActors("Guard"), TimeBlock.Wait(), BlockDefinition.End)
        assertContains(code, "// A With Actors section goes through its Actors in one frame, so this Block, which takes time, doesn't work in it.")
        assertFalse("_routineWhilePatrollingWait -=" in code)
        assertFalse("_waitOvershoot" in code, "No Wait carries anything.")
    }

    @Test
    fun whatTheValuesOfEachBlockThatTakesTimeReadIsThereHoweverAloneItIs() {
        val number = NumberValue.Property("pace", manager = "Game")
        val marker = PlaceValue.Marker(TextValue.Property("place", manager = "Game"))
        listOf(
            listOf(TimeBlock.Wait(number)),
            listOf(TimeBlock.WaitUntil(ConditionDefinition.Compare(number))),
            listOf(BlockDefinition.Repeat(number), TimeBlock.Wait(), BlockDefinition.End),
            listOf(BlockDefinition.If(ConditionDefinition.Compare(number)), TimeBlock.Wait(), BlockDefinition.End),
            listOf(MovingBlock.WalkTo(PlaceValue.Point(y = number))),
            listOf(MovingBlock.WalkTo(speed = number)),
            listOf(MovingBlock.Follow(marker)),
            listOf(MovingBlock.KeepAway(PlaceValue.Start, distance = number)),
            listOf(MovingBlock.Wander(pauseSeconds = number)),
            listOf(MovingBlock.TurnTowards(marker)),
            listOf(MovingBlock.Patrol(listOf(PlaceValue.Start, marker))),
            listOf(MovingBlock.SlowToStop(number)),
            listOf(MovingBlock.SlowToStop(NumberValue.Result("measure", manager = "Game"))),
        ).forEach { blocks -> assertReachesGame(EventDefinition(EventType.STATE_ROUTINE, state = "patrolling", blocks = blocks)) }
    }

    @Test
    fun whatTheMinimumTimeOfARuleReadsIsThereHoweverAloneItIs() = assertReachesGame(
        EventDefinition(EventType.DECIDE_STATE, blocks = listOf(BlockDefinition.SwitchState("patrolling", minimumSeconds = NumberValue.Property("pace", manager = "Game")))),
    )

    private fun assertReachesGame(event: EventDefinition) {
        val definition = ActorTypeDefinition("Guard", states = listOf("patrolling"), events = listOf(event))
        val game = ManagerTypeDefinition(
            "Game",
            properties = listOf(PropertyDefinition.Number("pace"), PropertyDefinition.Text("place")),
            events = listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "measure", result = CustomBlockResult.NUMBER, blocks = listOf(BlockDefinition.ResultNumber()))),
        )
        val code = ActorTypeCodeGenerator.generateActorType(definition, "com.example.game", actorTypes = listOf(definition), knownActorTypeNames = listOf("Guard"), managerTypes = listOf(game))
        assertContains(code, "gameManager.", message = "${event.blocks}")
        assertContains(code, "lateinit var gameManager: Game\n", message = "${event.blocks}")
    }

    @Test
    fun outsideARoutineABlockThatTakesTimeIsACommentAndRepeatForeversSectionRunsOnce() {
        val code = generate(
            ActorTypeDefinition("Guard", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(TimeBlock.Wait(), TimeBlock.RepeatForever, log, BlockDefinition.End)))),
        )
        assertContains(code, "        // This Block takes time, so it only works in a routine.\n        // This Block takes time, so it only works in a routine.\n        run {\n")
        assertEquals(code.count { it == '{' }, code.count { it == '}' })
    }

    @Test
    fun aChildsRoutineReplacesItsParentsAndRunningTheParentsEventIsAComment() {
        val parent = ActorTypeDefinition("Animal", states = listOf("idle"), events = listOf(EventDefinition(EventType.STATE_ROUTINE, state = "idle", blocks = listOf(TimeBlock.Wait(), log))))
        val child = ActorTypeDefinition("Cat", parent = "Animal", events = listOf(EventDefinition(EventType.STATE_ROUTINE, state = "idle", blocks = listOf(BlockDefinition.RunParentEvent, TimeBlock.Wait()))))
        val parentCode = generate(parent, listOf(child))
        assertContains(parentCode, "    protected var _routineStep = 0\n    protected var _routineRun = 0\n")
        assertContains(parentCode, "    protected open fun routineWhileIdle(deltaTimeInMilliseconds: Int) {\n")
        val childCode = generate(child, listOf(parent))
        assertContains(childCode, "    private var _routineWhileIdleWait = 0\n\n    override fun routineWhileIdle(deltaTimeInMilliseconds: Int) {\n")
        assertContains(childCode, "// A child's routine replaces its parent's, so Run the parent's Event doesn't work in one.")
    }

    @Test
    fun theRoutineOfAStateCarryingAnActorReachesItAsTheOtherActor() {
        val code = generate(
            ActorTypeDefinition(
                "Dog",
                states = listOf("idle", "chasing"),
                carriedActors = listOf(com.pandulapeter.kubrikoCreator.actors.CarriedActor("chasing", "target", "Dog")),
                events = listOf(EventDefinition(EventType.STATE_ROUTINE, state = "chasing", blocks = listOf(BlockDefinition.MoveTowardsOther(), TimeBlock.Wait()))),
            ),
        )
        assertContains(code, "STATE_CHASING -> _carriedChasing?.takeIf { !it.isRemoved }?.let { other -> routineWhileChasing(deltaTimeInMilliseconds, other) }")
        assertContains(code, "private fun routineWhileChasing(deltaTimeInMilliseconds: Int, other: Dog) {")
        assertTrue("velocity = (other.body.position - body.position).normalized() * 200f" in code)
    }

    @Test
    fun onlyTheFirstRoutineOfAFunctionIsWrittenWhateverComesBeforeIt() {
        val first = EventDefinition(EventType.STATE_ROUTINE, state = "patrolling", blocks = listOf(BlockDefinition.Log("first"), TimeBlock.Wait()))
        val second = first.copy(blocks = listOf(BlockDefinition.Log("second"), TimeBlock.Wait()))
        val type = ActorTypeDefinition("Guard", states = listOf("patrolling"), events = listOf(first, second))
        val scope = BlockScope.of(type, listOf(type))
        val code = buildString {
            with(EventFunctions) { appendFunction("private", EventFunctions.of(first, scope)!!, listOf(EventDefinition(EventType.EVERY_FRAME), first, second), scope, HashSet()) }
        }
        assertContains(code, "\"first\"")
        assertFalse("\"second\"" in code)
        assertContains(code, "when (_routineStep)")
    }
}
