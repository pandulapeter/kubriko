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
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.TimeBlock
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse

class RoutineLocalsCodeTest {
    private val steps = PropertyDefinition.Number("steps", initialValue = 3f)
    private val label = PropertyDefinition.Text("label", initialValue = "Hi")
    private val counting = listOf(BlockDefinition.ChangeNumber("steps", NumberValue.Fixed(1f)), TimeBlock.Wait(), BlockDefinition.Log("{label}"))

    private fun generate(definition: ActorTypeDefinition) =
        ActorTypeCodeGenerator.generateActorType(definition, "com.example.game", actorTypes = listOf(definition), knownActorTypeNames = listOf(definition.name))

    @Test
    fun aStateRoutineKeepsTheLocalValuesItChangesInFieldsThatStartOverWithEachRun() {
        val code = generate(ActorTypeDefinition("Guard", states = listOf("patrolling"), events = listOf(EventDefinition(EventType.STATE_ROUTINE, state = "patrolling", locals = listOf(steps, label), blocks = counting))))
        assertContains(code, "    private var _routineWhilePatrollingLocalsRun = -1\n    private var _routineWhilePatrolling_steps = 3f\n")
        assertContains(
            code,
            "    private fun routineWhilePatrolling(deltaTimeInMilliseconds: Int) {\n" +
                "        if (_routineWhilePatrollingLocalsRun != _routineRun) {\n            _routineWhilePatrollingLocalsRun = _routineRun\n            _routineWhilePatrolling_steps = 3f\n        }\n" +
                "        val label = \"Hi\"\n        var steps = _routineWhilePatrolling_steps\n        try {\n            val _run = _routineRun\n",
        )
        assertContains(code, "        } finally {\n            _routineWhilePatrolling_steps = steps\n        }\n    }\n")
        assertFalse("_routineWhilePatrolling_label" in code)
    }

    @Test
    fun aNamedRoutineAndACustomBlockThatTakesTimeStartTheirsOverWithTheirOwnRuns() {
        val routine = EventDefinition(EventType.ROUTINE, routine = "patrol", locals = listOf(steps), blocks = counting.dropLast(1) + BlockDefinition.CallBlock("walk"))
        val walk = EventDefinition(EventType.CUSTOM_BLOCK, name = "walk", locals = listOf(steps), blocks = counting.dropLast(1))
        val code = ManagerTypeCodeGenerator.generateManagerType(ManagerTypeDefinition("Hud", events = listOf(routine, walk)), "com.example.game")
        assertContains(code, "        if (_runPatrolRoutineLocalsRun != _runPatrolRoutineRun) {\n")
        assertContains(code, "        if (_walkBlockLocalsRun != _walkBlockRun) {\n            _walkBlockLocalsRun = _walkBlockRun\n            _walkBlock_steps = 3f\n        }\n")
    }

    @Test
    fun localValuesNoBlockChangesNeedNoField() {
        val code = generate(ActorTypeDefinition("Guard", events = listOf(EventDefinition(EventType.ROUTINE, routine = "patrol", locals = listOf(label), blocks = counting.drop(1)))))
        assertContains(code, "    private fun runPatrolRoutine(deltaTimeInMilliseconds: Int) {\n        val label = \"Hi\"\n        val _run = _runPatrolRoutineRun\n")
        assertFalse("LocalsRun" in code)
    }
}
