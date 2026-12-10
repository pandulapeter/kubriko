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
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.RoutineBlock
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NamedRoutineCodeTest {
    private val log = BlockDefinition.Log("Hi")

    private fun generate(definition: ActorTypeDefinition, others: List<ActorTypeDefinition> = emptyList()) =
        ActorTypeCodeGenerator.generateActorType(definition, "com.example.game", actorTypes = listOf(definition) + others, knownActorTypeNames = (listOf(definition) + others).map { it.name })

    private fun guard(vararg events: EventDefinition) = generate(ActorTypeDefinition("Guard", events = events.toList()))

    private val patrol = EventDefinition(EventType.ROUTINE, routine = "patrol", blocks = listOf(log, TimeBlock.Wait(NumberValue.Fixed(2f)), log))

    @Test
    fun aRoutineKeepsItsStepInFieldsOfItsOwnAndRunsAfterTheEveryFrameEventsWhileItRuns() {
        val code = guard(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(log)), patrol)
        assertContains(code, "    private var _runPatrolRoutineStep = -1\n    private var _runPatrolRoutineRun = 0\n")
        assertContains(
            code,
            "        onEveryFrame(deltaTimeInMilliseconds)\n        val _runPatrolRoutineRunBefore = _runPatrolRoutineRun\n" +
                "        if (_runPatrolRoutineStep != -1 && _runPatrolRoutineRun == _runPatrolRoutineRunBefore && !isRemoved) runPatrolRoutine(deltaTimeInMilliseconds)\n",
        )
        assertContains(code, "    private fun runPatrolRoutine(deltaTimeInMilliseconds: Int) {\n        val _run = _runPatrolRoutineRun\n        var _waitOvershoot = 0\n        while (true) {\n            when (_runPatrolRoutineStep) {\n")
        assertContains(code, "_runPatrolRoutineWait = (2000 - _waitOvershoot).coerceAtLeast(0)\n                    _waitOvershoot = 0\n                    if (_run != _runPatrolRoutineRun || isRemoved) return\n                    _runPatrolRoutineStep = 1\n")
    }

    @Test
    fun startingARoutineLeavesOneThatRunsAloneUnlessItRestartsAndStoppingEndsItsRun() {
        val code = guard(patrol, EventDefinition(EventType.EVERY_FRAME, blocks = listOf(RoutineBlock.StartRoutine("patrol"), RoutineBlock.StartRoutine("patrol", restarts = true), RoutineBlock.StopRoutine("patrol"))))
        assertContains(
            code,
            "        if (_runPatrolRoutineStep == -1) {\n            _runPatrolRoutineStep = 0\n            _runPatrolRoutineRun++\n        }\n" +
                "        _runPatrolRoutineStep = 0\n        _runPatrolRoutineRun++\n" +
                "        _runPatrolRoutineStep = -1\n        _runPatrolRoutineRun++\n",
        )
    }

    @Test
    fun aBlockNamingNoRoutineOfTheTypeIsAComment() {
        val code = guard(patrol, EventDefinition(EventType.EVERY_FRAME, blocks = listOf(RoutineBlock.StartRoutine("missing"), RoutineBlock.StopRoutine())))
        assertContains(code, "        // Choose one of the routines of Guard for this Block.\n        // Choose one of the routines of Guard for this Block.\n")
        assertFalse("_runMissingRoutineStep" in code)
    }

    @Test
    fun aRoutineWithoutBlocksStillHasTheFieldsItsBlocksReachButIsNeverCalled() {
        val code = guard(EventDefinition(EventType.ROUTINE, routine = "idle"), EventDefinition(EventType.EVERY_FRAME, blocks = listOf(RoutineBlock.StartRoutine("idle"))))
        assertContains(code, "    private var _runIdleRoutineStep = -1\n")
        assertFalse("runIdleRoutine(" in code)
    }

    @Test
    fun aRoutineWithANameThatCantNameAFunctionIsNotGenerated() {
        assertFalse("Routine" in guard(EventDefinition(EventType.ROUTINE, routine = "Not a name", blocks = listOf(log))))
    }

    @Test
    fun aFamilyKnowsItsRoutinesByNameAndAChildsReplacesItsParents() {
        val parent = ActorTypeDefinition("Animal", events = listOf(patrol))
        val child = ActorTypeDefinition("Cat", parent = "Animal", events = listOf(EventDefinition(EventType.ROUTINE, routine = "patrol", blocks = listOf(TimeBlock.Wait()))))
        val parentCode = generate(parent, listOf(child))
        assertContains(parentCode, "    protected var _runPatrolRoutineStep = -1\n")
        assertContains(parentCode, "    protected open fun runPatrolRoutine(deltaTimeInMilliseconds: Int) {\n")
        assertContains(generate(child, listOf(parent)), "    override fun runPatrolRoutine(deltaTimeInMilliseconds: Int) {\n")
    }

    @Test
    fun aManagerTypesRoutineRunsInItsUpdateOnceTheGameRuns() {
        val code = ManagerTypeCodeGenerator.generateManagerType(
            ManagerTypeDefinition("Game", events = listOf(patrol, EventDefinition(EventType.GAME_STARTED, blocks = listOf(RoutineBlock.StartRoutine("patrol"))))),
            "com.example.game",
        )
        assertContains(code, "        if (_runPatrolRoutineStep != -1 && _runPatrolRoutineRun == _runPatrolRoutineRunBefore) runPatrolRoutine(deltaTimeInMilliseconds)\n")
        assertContains(code, "if (_run != _runPatrolRoutineRun) return\n")
    }

    @Test
    fun aRoutineStartedByAnotherBeginsOnTheNextFrameWhicheverNameComesFirst() {
        fun codeOf(starter: String, started: String) = guard(
            EventDefinition(EventType.ROUTINE, routine = starter, blocks = listOf(RoutineBlock.StartRoutine(started), TimeBlock.Wait())),
            EventDefinition(EventType.ROUTINE, routine = started, blocks = listOf(log)),
        )
        listOf("alpha" to "beta", "zeta" to "beta").forEach { (starter, started) ->
            val code = codeOf(starter, started)
            val field = "_run${started.replaceFirstChar { it.uppercase() }}Routine"
            assertContains(code, "        val ${field}RunBefore = ${field}Run\n")
            assertContains(code, "if (${field}Step != -1 && ${field}Run == ${field}RunBefore && !isRemoved)")
            assertTrue(code.indexOf("val ${field}RunBefore") < code.indexOf("if (_run${starter.replaceFirstChar { it.uppercase() }}RoutineStep != -1"), "Noted before $starter runs.")
        }
    }

    @Test
    fun aRoutineTheStatesRoutineStartsBeginsOnTheNextFrame() {
        val code = generate(
            ActorTypeDefinition(
                "Guard",
                states = listOf("idle"),
                events = listOf(patrol, EventDefinition(EventType.STATE_ROUTINE, state = "idle", blocks = listOf(RoutineBlock.StartRoutine("patrol"), TimeBlock.Wait()))),
            ),
        )
        val update = code.substringAfter("override fun update(")
        assertTrue(update.indexOf("val _runPatrolRoutineRunBefore = _runPatrolRoutineRun") in 0..<update.indexOf("routineWhileIdle(deltaTimeInMilliseconds)"), "Noted before the state's routine runs.")
    }
}
