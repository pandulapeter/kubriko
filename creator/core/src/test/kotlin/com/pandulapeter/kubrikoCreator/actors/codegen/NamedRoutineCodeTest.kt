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
        assertContains(code, "        onEveryFrame(deltaTimeInMilliseconds)\n        if (_runPatrolRoutineStep != -1 && !isRemoved) runPatrolRoutine(deltaTimeInMilliseconds)\n")
        assertContains(code, "    private fun runPatrolRoutine(deltaTimeInMilliseconds: Int) {\n        val _run = _runPatrolRoutineRun\n        while (true) {\n            when (_runPatrolRoutineStep) {\n")
        assertContains(code, "_runPatrolRoutineWait = 2000\n                    if (_run != _runPatrolRoutineRun || isRemoved) return\n                    _runPatrolRoutineStep = 1\n")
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
        assertContains(code, "        if (isInSceneEditor || !stateManager.isRunning.value) return\n        if (_runPatrolRoutineStep != -1) runPatrolRoutine(deltaTimeInMilliseconds)\n")
        assertContains(code, "if (_run != _runPatrolRoutineRun) return\n")
    }
}
