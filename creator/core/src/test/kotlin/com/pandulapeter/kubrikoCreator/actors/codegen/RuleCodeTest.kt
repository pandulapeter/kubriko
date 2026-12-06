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
import com.pandulapeter.kubrikoCreator.actors.ActorTypeValue
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.CarriedActor
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.WhichActors
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class RuleCodeTest {
    private val goblin = ActorTypeDefinition("Goblin")
    private val villager = ActorTypeDefinition(
        "Villager",
        states = listOf("wandering", "fleeing", "sleeping", "working"),
        carriedActors = listOf(CarriedActor("fleeing", "scarer", "Goblin")),
        events = listOf(
            EventDefinition(
                EventType.DECIDE_STATE,
                blocks = listOf(
                    BlockDefinition.If(ConditionDefinition.Distance(ActorTypeValue.Fixed("Goblin"), value = NumberValue.Fixed(300f))),
                    BlockDefinition.WithActors("Goblin", which = WhichActors.NEAREST),
                    BlockDefinition.SwitchState("fleeing"),
                    BlockDefinition.End,
                    BlockDefinition.End,
                    BlockDefinition.If(ConditionDefinition.Chance()),
                    BlockDefinition.SwitchState("sleeping"),
                    BlockDefinition.End,
                    BlockDefinition.SwitchState("wandering"),
                ),
            ),
            EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.If(ConditionDefinition.Chance()), BlockDefinition.SwitchState("working"), BlockDefinition.End)),
        ),
    )

    private fun generate(definition: ActorTypeDefinition, others: List<ActorTypeDefinition> = emptyList()) =
        ActorTypeCodeGenerator.generateActorType(definition, "com.example.game", actorTypes = listOf(definition) + others, knownActorTypeNames = (listOf(definition) + others).map { it.name })

    private fun dog(vararg events: EventDefinition) = ActorTypeDefinition("Dog", states = listOf("idle", "running", "sleeping"), events = events.toList())

    @Test
    fun theFirstRuleReachedSwitchesUnlessTheStateIsHeldAboveItAndEndsTheRules() {
        val code = generate(villager, listOf(goblin))
        assertContains(code, "        _carriedFleeing.let { if (it != null && it.isRemoved) switchState(_firstState) }\n        if (isRemoved) return\n        onDecideState()\n        if (isRemoved) return\n        onEveryFrame(deltaTimeInMilliseconds)\n")
        assertContains(
            code,
            "            GeneratedActorTypes.withNearest<Goblin>(actorManager.allActors.value, this, { it.isRemoved }) { other ->\n" +
                "                if (0 < _heldAt) {\n                    switchState(STATE_FLEEING, other, byRule = true)\n                } else if (currentState == STATE_FLEEING) {\n                    _heldAt = Int.MAX_VALUE\n                }\n                return\n            }\n",
        )
        assertContains(code, "            if (1 < _heldAt) {\n                switchState(STATE_SLEEPING, byRule = true)\n            } else if (currentState == STATE_SLEEPING) {\n                _heldAt = Int.MAX_VALUE\n            }\n            return\n")
        assertContains(code, "        if (2 < _heldAt) {\n            switchState(STATE_WANDERING, byRule = true)\n        } else if (currentState == STATE_WANDERING) {\n            _heldAt = Int.MAX_VALUE\n        }\n        return\n    }\n")
        assertContains(code, "    private var _heldAt = Int.MAX_VALUE\n")
    }

    @Test
    fun aSwitchElsewhereHoldsItsStateAtItsFirstRuleOrOneWithoutAtTheFirstRuleOutsideEverySection() {
        val code = generate(villager, listOf(goblin))
        assertContains(code, "    private fun switchState(state: Int, carried: Actor? = null, byRule: Boolean = false) {\n        if (byRule) _heldAt = Int.MAX_VALUE\n        if (!_canCarry(state, carried)) return\n        _heldAt = if (byRule) Int.MAX_VALUE else _rankOf(state)\n")
        assertContains(code, "    private fun _rankOf(state: Int): Int = when (state) {\n        STATE_WANDERING -> 2\n        STATE_FLEEING -> 0\n        STATE_SLEEPING -> 1\n        STATE_WORKING -> 2\n        else -> 3\n    }\n")
    }

    @Test
    fun aStateNoRuleSwitchesToHoldsBelowEveryRuleWhenEachHasACondition() {
        val code = generate(dog(EventDefinition(EventType.DECIDE_STATE, blocks = listOf(BlockDefinition.If(ConditionDefinition.Chance()), BlockDefinition.SwitchState("running"), BlockDefinition.End))))
        assertContains(code, "        STATE_IDLE -> 1\n        STATE_RUNNING -> 0\n        STATE_SLEEPING -> 1\n        else -> 1\n")
        assertContains(code, "    private fun switchState(state: Int, byRule: Boolean = false) {\n        _heldAt = if (byRule) Int.MAX_VALUE else _rankOf(state)\n        if (state == currentState) return\n")
    }

    @Test
    fun rulesAreNumberedAcrossTheDecideTheStateEventsInOrder() {
        val code = generate(
            dog(
                EventDefinition(EventType.DECIDE_STATE, blocks = listOf(BlockDefinition.If(ConditionDefinition.Chance()), BlockDefinition.SwitchState("running"), BlockDefinition.End)),
                EventDefinition(EventType.DECIDE_STATE, blocks = listOf(BlockDefinition.SwitchState("idle"), BlockDefinition.SwitchState("missing"))),
            ),
        )
        assertContains(code, "        if (1 < _heldAt) {\n            switchState(STATE_IDLE, byRule = true)\n        } else if (currentState == STATE_IDLE) {\n            _heldAt = Int.MAX_VALUE\n        }\n")
        assertContains(code, "        // Choose one of this Actor type's states for this Block.\n")
        assertContains(code, "        STATE_IDLE -> 1\n        STATE_RUNNING -> 0\n        STATE_SLEEPING -> 1\n        else -> 2\n")
    }

    @Test
    fun aSwitchInTheStartedEventOfTheStateARuleSwitchesToHoldsWhatItSwitchesTo() {
        val code = generate(
            dog(
                EventDefinition(EventType.DECIDE_STATE, blocks = listOf(BlockDefinition.SwitchState("sleeping"))),
                EventDefinition(EventType.STATE_STARTED, state = "sleeping", blocks = listOf(BlockDefinition.SwitchState("running"))),
            ),
        )
        assertContains(code, "    private fun switchState(state: Int, byRule: Boolean = false) {\n        _heldAt = if (byRule) Int.MAX_VALUE else _rankOf(state)\n        if (state == currentState) return\n        currentState = state\n        if (!isRemoved) _startState()\n    }\n")
        assertContains(code, "        if (0 < _heldAt) {\n            switchState(STATE_SLEEPING, byRule = true)\n        } else if (currentState == STATE_SLEEPING) {\n            _heldAt = Int.MAX_VALUE\n        }\n        return\n    }\n")
        assertContains(code, "    private fun onSleepingStarted() {\n        switchState(STATE_RUNNING)\n")
    }

    @Test
    fun aStateAnEndedEventCantCarryIntoLeavesTheSwitchedToStateHeldAsItsOwnSwitchSays() {
        val code = generate(
            villager.copy(events = villager.events + EventDefinition(EventType.STATE_ENDED, state = "wandering", blocks = listOf(BlockDefinition.SwitchState("working")))),
            listOf(goblin),
        )
        assertContains(code, "        if (!_canCarry(_nextState, _nextCarried)) {\n            _nextState = state\n            _nextCarried = carried\n            _heldAt = if (byRule) Int.MAX_VALUE else _rankOf(state)\n        }\n")
    }

    @Test
    fun aSwitchThatCantHandOnWhatItsStateCarriesIsNoRule() {
        val code = generate(
            villager.copy(events = listOf(EventDefinition(EventType.DECIDE_STATE, blocks = listOf(BlockDefinition.SwitchState("fleeing"), BlockDefinition.SwitchState("wandering"))))),
            listOf(goblin),
        )
        assertContains(code, "        // Switching to fleeing hands it another Actor, of Goblin, and there is none here.\n        if (0 < _heldAt) {\n            switchState(STATE_WANDERING, byRule = true)\n")
        assertContains(code, "        STATE_FLEEING -> 0\n")
    }

    @Test
    fun aDecideTheStateEventIsNeverLimitedToAState() {
        assertEquals(null, EventDefinition(EventType.DECIDE_STATE, state = "missing").trigger.state)
    }

    @Test
    fun aChildsRulesAreCountedInItsOwnScopeWhereASiblingsStateIsntOne() {
        val animal = ActorTypeDefinition("Animal", states = listOf("idle"))
        val cat = ActorTypeDefinition("Cat", parent = "Animal", states = listOf("purring"))
        val dog = ActorTypeDefinition(
            "Dog",
            parent = "Animal",
            states = listOf("barking"),
            events = listOf(
                EventDefinition(
                    EventType.DECIDE_STATE,
                    blocks = listOf(BlockDefinition.SwitchState("purring"), BlockDefinition.If(ConditionDefinition.Chance()), BlockDefinition.SwitchState("barking"), BlockDefinition.End, BlockDefinition.SwitchState("idle")),
                ),
            ),
        )
        val code = generate(animal, listOf(cat, dog))
        assertContains(code, "        is Dog -> when (state) {\n            STATE_IDLE -> 1\n            STATE_PURRING -> 1\n            STATE_BARKING -> 0\n            else -> 2\n        }\n")
        assertContains(generate(dog, listOf(animal, cat)), "            if (0 < _heldAt) {\n                switchState(STATE_BARKING, byRule = true)\n")
    }

    @Test
    fun aRuleKeepsTheStateItSwitchedToForItsMinimumTimeFromItselfDownWhileTheRulesAboveStillDecide() {
        val code = generate(
            dog(
                EventDefinition(
                    EventType.DECIDE_STATE,
                    blocks = listOf(
                        BlockDefinition.If(ConditionDefinition.Chance()),
                        BlockDefinition.SwitchState("running", minimumSeconds = NumberValue.Fixed(1.5f)),
                        BlockDefinition.End,
                        BlockDefinition.SwitchState("idle", minimumSeconds = NumberValue.Random(1f, 2f)),
                    ),
                ),
                EventDefinition(EventType.STATE_ENDED, state = "running", blocks = listOf(BlockDefinition.Log("Ran"))),
            ),
        )
        assertContains(code, "        _timeInState += deltaTimeInMilliseconds\n        if (_timeInState >= _minimumTimeInState) _keptAt = Int.MAX_VALUE\n        _hasEnteredState = false\n        onDecideState()\n        if (isRemoved) return\n")
        assertContains(
            code,
            "            if (0 < _heldAt && 0 < _keptAt) {\n                switchState(STATE_RUNNING, byRule = true)\n" +
                "                if (currentState == STATE_RUNNING && _hasEnteredState) {\n                    _minimumTimeInState = 1500\n                    _keptAt = 0\n                }\n            } else if",
        )
        assertContains(code, "        if (1 < _heldAt && 1 < _keptAt) {\n            switchState(STATE_IDLE, byRule = true)\n            if (currentState == STATE_IDLE && _hasEnteredState) {\n                _minimumTimeInState = (")
        assertContains(code, "        currentState = _nextState\n        _timeInState = 0L\n        _minimumTimeInState = 0L\n        _keptAt = Int.MAX_VALUE\n        _hasEnteredState = true\n")
        assertContains(code, "    private var _timeInState = 0L\n    private var _minimumTimeInState = 0L\n    private var _keptAt = Int.MAX_VALUE\n    private var _hasEnteredState = false\n")
    }

    @Test
    fun aMinimumTimeOfNothingOrOutsideTheRulesKeepsNothing() {
        val code = generate(
            dog(
                EventDefinition(EventType.DECIDE_STATE, blocks = listOf(BlockDefinition.SwitchState("idle", minimumSeconds = NumberValue.Fixed(0f)), BlockDefinition.SwitchState("running", minimumSeconds = NumberValue.Fixed(-0f)))),
                EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.SwitchState("running", minimumSeconds = NumberValue.Fixed(3f)))),
            ),
        )
        assertFalse("_timeInState" in code)
        assertContains(code, "        onDecideState()\n")
        assertContains(code, "        switchState(STATE_RUNNING)\n")
    }

    @Test
    fun aTypeWithoutRulesHoldsNothing() {
        val code = generate(dog(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.SwitchState("running")))))
        assertFalse("_heldAt" in code)
        assertFalse("_rankOf" in code)
        assertFalse("onDecideState" in code)
    }

    @Test
    fun aChildsRulesReplaceItsParentsAndRunningTheParentsEventIsLeftAsAComment() {
        val animal = ActorTypeDefinition(
            "Animal",
            states = listOf("idle", "running"),
            events = listOf(EventDefinition(EventType.DECIDE_STATE, blocks = listOf(BlockDefinition.SwitchState("idle")))),
        )
        val cat = ActorTypeDefinition(
            "Cat",
            parent = "Animal",
            events = listOf(EventDefinition(EventType.DECIDE_STATE, blocks = listOf(BlockDefinition.RunParentEvent, BlockDefinition.If(ConditionDefinition.Chance()), BlockDefinition.SwitchState("running"), BlockDefinition.End))),
        )
        val dog = ActorTypeDefinition("Dog", parent = "Animal")
        val code = generate(animal, listOf(cat, dog))
        assertContains(code, "    private fun _rankOf(state: Int): Int = when (this) {\n        is Cat -> when (state) {\n            STATE_IDLE -> 1\n            STATE_RUNNING -> 0\n            else -> 1\n        }\n        else -> when (state) {\n            STATE_IDLE -> 0\n            STATE_RUNNING -> 0\n            else -> 1\n        }\n    }\n")
        assertContains(code, "    protected var _heldAt = Int.MAX_VALUE\n")
        val catCode = generate(cat, listOf(animal, dog))
        assertContains(catCode, "            if (0 < _heldAt) {\n                switchState(STATE_RUNNING, byRule = true)\n            } else if (currentState == STATE_RUNNING) {\n                _heldAt = Int.MAX_VALUE\n            }\n            return\n")
        assertContains(catCode, "    override fun onDecideState() {\n        // A child's rules replace its parent's, so Run the parent's Event doesn't work in a Decide the state Event.\n")
        assertFalse("super.onDecideState()" in catCode)
    }

    @Test
    fun aManagerTypesDecideTheStateEventIsLeftOut() {
        val code = ManagerTypeCodeGenerator.generateManagerType(
            ManagerTypeDefinition("Rules", events = listOf(EventDefinition(EventType.DECIDE_STATE, blocks = listOf(BlockDefinition.Log())))),
            "com.example.game",
        )
        assertFalse("onDecideState" in code)
    }
}
