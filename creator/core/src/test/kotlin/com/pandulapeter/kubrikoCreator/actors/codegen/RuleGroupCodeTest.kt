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
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class RuleGroupCodeTest {
    private val states = listOf("idle", "running", "fleeing", "playing")
    private val animal = ActorTypeDefinition(
        "Animal",
        states = states,
        events = listOf(
            EventDefinition(EventType.DECIDE_STATE, group = "danger", blocks = listOf(BlockDefinition.If(ConditionDefinition.Chance()), BlockDefinition.SwitchState("fleeing"), BlockDefinition.End)),
            EventDefinition(EventType.DECIDE_STATE, group = "calm", blocks = listOf(BlockDefinition.SwitchState("idle"))),
        ),
    )

    private fun child(name: String, vararg events: EventDefinition) = ActorTypeDefinition(name, parent = "Animal", events = events.toList())

    private fun generate(definition: ActorTypeDefinition, others: List<ActorTypeDefinition>) =
        ActorTypeCodeGenerator.generateActorType(definition, "com.example.game", actorTypes = listOf(definition) + others, knownActorTypeNames = (listOf(definition) + others).map { it.name })

    private fun groups(types: List<ActorTypeDefinition>): RuleGroupCode {
        val family = ActorTypeFamily(types)
        return RuleGroupCode(family) { name -> BlockScope.of(checkNotNull(family.definitionOf(name)), types, family = family) }
    }

    @Test
    fun aChildsRulesOfAGroupGoBeforeOrAfterItsParentsWhereItRunsTheParentsEvent() {
        val dog = child(
            "Dog",
            EventDefinition(EventType.DECIDE_STATE, group = "calm", blocks = listOf(BlockDefinition.If(ConditionDefinition.Chance()), BlockDefinition.SwitchState("running"), BlockDefinition.End, BlockDefinition.RunParentEvent, BlockDefinition.SwitchState("playing"))),
        )
        val rules = groups(listOf(animal, dog)).rulesOf("Dog")
        assertEquals(listOf("fleeing", "running", "idle", "playing"), rules.map { it.state })
        assertEquals(listOf(false, false, true, true), rules.map { it.isUnconditional })
        val code = generate(dog, listOf(animal))
        assertContains(code, "    override fun onDecideStateCalm(_first: Int) {\n        if (KubrikoWiring.random.nextFloat() * 100f < 50f) {\n            if (_first < _heldAt) {\n")
        assertContains(code, "        super.onDecideStateCalm(_first + 1)\n        if (_isDecided || isRemoved) return\n        if (_first + 2 < _heldAt) {\n            switchState(STATE_PLAYING, byRule = true)\n")
        assertContains(code, "        _isDecided = true\n        return\n    }\n")
        assertFalse("override fun onDecideStateDanger" in code)
    }

    @Test
    fun aChildsGroupWithoutRunningTheParentsEventReplacesTheParentsRulesOfItOnly() {
        val cat = child("Cat", EventDefinition(EventType.DECIDE_STATE, group = "calm", blocks = listOf(BlockDefinition.SwitchState("playing"))))
        assertEquals(listOf("fleeing", "playing"), groups(listOf(animal, cat)).rulesOf("Cat").map { it.state })
        val code = generate(cat, listOf(animal))
        assertFalse("super.onDecideStateCalm" in code)
    }

    @Test
    fun aChildsNewGroupsComeAfterItsParentsAndEachClassCallsItsGroupsWhereTheirRulesStart() {
        val dog = child(
            "Dog",
            EventDefinition(EventType.DECIDE_STATE, group = "play", blocks = listOf(BlockDefinition.SwitchState("playing"))),
            EventDefinition(EventType.DECIDE_STATE, group = "danger", blocks = listOf(BlockDefinition.SwitchState("running"), BlockDefinition.RunParentEvent)),
        )
        val cat = child("Cat")
        assertEquals(listOf("danger", "calm", "play"), groups(listOf(animal, dog, cat)).groupsOf("Dog"))
        val dogCode = generate(dog, listOf(animal, cat))
        assertContains(
            dogCode,
            "    override fun _decideState() {\n        _isDecided = false\n        onDecideStateDanger(0)\n        if (_isDecided || isRemoved) return\n" +
                "        onDecideStateCalm(2)\n        if (_isDecided || isRemoved) return\n        onDecideStatePlay(3)\n    }\n",
        )
        assertFalse("_decideState" in generate(cat, listOf(animal, dog)))
        val animalCode = generate(animal, listOf(dog, cat))
        assertContains(animalCode, "    protected open fun _decideState() {\n        _isDecided = false\n        onDecideStateDanger(0)\n        if (_isDecided || isRemoved) return\n        onDecideStateCalm(1)\n    }\n")
        assertContains(animalCode, "    protected open fun onDecideStatePlay(_first: Int) {\n    }\n")
        assertContains(animalCode, "        is Dog -> when (state) {\n            STATE_IDLE -> 2\n            STATE_RUNNING -> 0\n            STATE_FLEEING -> 1\n            STATE_PLAYING -> 3\n            else -> 4\n        }\n")
    }

    @Test
    fun theParentsRulesRunInsideASectionDecideOnlyThere() {
        val dog = child("Dog", EventDefinition(EventType.DECIDE_STATE, group = "calm", blocks = listOf(BlockDefinition.If(ConditionDefinition.Chance()), BlockDefinition.RunParentEvent, BlockDefinition.End)))
        val code = generate(animal, listOf(dog))
        assertContains(code, "        is Dog -> when (state) {\n            STATE_IDLE -> 1\n            STATE_RUNNING -> 2\n")
    }

    @Test
    fun aTypeWithoutAFamilyReadsItsRulesGroupByGroupInOneFunction() {
        val dog = ActorTypeDefinition(
            "Dog",
            states = states,
            events = listOf(
                EventDefinition(EventType.DECIDE_STATE, blocks = listOf(BlockDefinition.If(ConditionDefinition.Chance()), BlockDefinition.SwitchState("running"), BlockDefinition.End)),
                EventDefinition(EventType.DECIDE_STATE, group = "calm", blocks = listOf(BlockDefinition.SwitchState("idle"))),
                EventDefinition(EventType.DECIDE_STATE, blocks = listOf(BlockDefinition.If(ConditionDefinition.Chance()), BlockDefinition.SwitchState("playing"), BlockDefinition.End)),
                EventDefinition(EventType.DECIDE_STATE, group = "Not a group", blocks = listOf(BlockDefinition.SwitchState("fleeing"))),
            ),
        )
        val code = generate(dog, emptyList())
        assertContains(code, "        onDecideState()\n")
        assertFalse("_decideState" in code)
        assertFalse("_isDecided" in code)
        assertFalse("STATE_FLEEING, byRule" in code)
        assertContains(code, "            if (1 < _heldAt) {\n                switchState(STATE_PLAYING, byRule = true)\n")
        assertContains(code, "        if (2 < _heldAt) {\n            switchState(STATE_IDLE, byRule = true)\n")
    }

    @Test
    fun aChildsRulesCheckTheMinimumTimeOfAParentsRuleInAnotherGroup() {
        val keeping = animal.copy(
            events = listOf(EventDefinition(EventType.DECIDE_STATE, group = "danger", blocks = listOf(BlockDefinition.SwitchState("fleeing", minimumSeconds = NumberValue.Fixed(2f))))),
        )
        val dog = child("Dog", EventDefinition(EventType.DECIDE_STATE, group = "calm", blocks = listOf(BlockDefinition.SwitchState("playing"))))
        assertContains(generate(dog, listOf(keeping)), "        if (_first < _heldAt && _first < _keptAt) {\n            switchState(STATE_PLAYING, byRule = true)\n")
    }
}
