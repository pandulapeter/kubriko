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
import com.pandulapeter.kubrikoCreator.actors.CarriedActor
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class StateCodeTest {
    private val log = BlockDefinition.Log("Hi")

    private fun generate(definition: ActorTypeDefinition, others: List<ActorTypeDefinition> = emptyList()) =
        ActorTypeCodeGenerator.generateActorType(definition, "com.example.game", actorTypes = listOf(definition) + others, knownActorTypeNames = (listOf(definition) + others).map { it.name })

    @Test
    fun aTypeWithoutStatesGeneratesNothingForThem() {
        val code = generate(ActorTypeDefinition("Dog", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(log)))))
        assertFalse("currentState" in code)
        assertFalse("switchState" in code)
        assertContains(code, "        onEveryFrame(deltaTimeInMilliseconds)\n")
    }

    @Test
    fun anActorStartsInItsFirstStateAndSwitchesWithoutEndingWhenNoStateHasAnEndedEvent() {
        val code = generate(
            ActorTypeDefinition(
                "Dog",
                states = listOf("idle", "fleeing"),
                events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.If(ConditionDefinition.InState("idle")), BlockDefinition.SwitchState("fleeing"), BlockDefinition.End))),
            ),
        )
        assertContains(code, "    var currentState = STATE_IDLE\n        private set\n")
        assertContains(code, "        if (currentState == STATE_IDLE) {\n            switchState(STATE_FLEEING)\n")
        assertContains(code, "    private fun switchState(state: Int) {\n        if (state == currentState) return\n        currentState = state\n    }\n")
        assertContains(code, "        const val STATE_IDLE = 0\n        const val STATE_FLEEING = 1\n")
        assertFalse("_nextState" in code)
        assertFalse("_startState" in code)
    }

    @Test
    fun theFirstStateStartsOnceTheAddedEventRanAndSwitchingEndsTheStateBeforeStartingTheNext() {
        val code = generate(
            ActorTypeDefinition(
                "Dog",
                states = listOf("idle", "fleeing"),
                events = listOf(
                    EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(log)),
                    EventDefinition(EventType.STATE_STARTED, state = "idle", blocks = listOf(log)),
                    EventDefinition(EventType.STATE_ENDED, state = "idle", blocks = listOf(BlockDefinition.SwitchState("fleeing"))),
                ),
            ),
        )
        assertContains(code, "            onAddedToScene(kubriko)\n            if (!isRemoved) _startState()\n")
        assertContains(code, "        if (_isEndingState) {\n            _nextState = state\n            return\n        }\n")
        assertContains(code, "        when (currentState) {\n            STATE_IDLE -> onIdleEnded()\n        }\n        _isEndingState = false\n        if (_nextState == currentState) return\n        currentState = _nextState\n        if (!isRemoved) _startState()\n")
        assertContains(code, "    private fun _startState() {\n        when (currentState) {\n            STATE_IDLE -> onIdleStarted()\n        }\n    }\n")
    }

    @Test
    fun anEventLimitedToAStateRunsInAFunctionOfItsOwnAfterTheOneForEveryState() {
        val code = generate(
            ActorTypeDefinition(
                "Dog",
                states = listOf("idle", "fleeing"),
                events = listOf(
                    EventDefinition(EventType.EVERY_FRAME, blocks = listOf(log)),
                    EventDefinition(EventType.EVERY_FRAME, state = "fleeing", blocks = listOf(BlockDefinition.Stop())),
                    EventDefinition(EventType.EVERY_FRAME, state = "idle"),
                    EventDefinition(EventType.REMOVED_FROM_SCENE, state = "idle", blocks = listOf(log)),
                    EventDefinition(EventType.EVERY_FRAME, state = "missing", blocks = listOf(log)),
                ),
            ),
        )
        assertContains(code, "        _onEveryFrame(deltaTimeInMilliseconds)\n")
        assertContains(code, "    private fun _onEveryFrame(deltaTimeInMilliseconds: Int) {\n        onEveryFrame(deltaTimeInMilliseconds)\n        if (isRemoved) return\n        when (currentState) {\n            STATE_FLEEING -> onEveryFrameWhileFleeing(deltaTimeInMilliseconds)\n        }\n    }\n")
        assertContains(code, "    private fun _onRemovedFromScene() {\n        when (currentState) {\n            STATE_IDLE -> onRemovedFromSceneWhileIdle()\n        }\n    }\n")
        assertFalse("WhileMissing" in code)
        assertFalse("onEveryFrameWhileIdle" in code)
    }

    @Test
    fun aFamilyDeclaresEveryMembersStatesAndHooksAndItsActorsStartInTheirOwnLinesFirstState() {
        val animal = ActorTypeDefinition("Animal", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(log))))
        val dog = ActorTypeDefinition("Dog", parent = "Animal", states = listOf("sitting"), events = listOf(EventDefinition(EventType.EVERY_FRAME, state = "sitting", blocks = listOf(BlockDefinition.SwitchState("sitting")))))
        val base = generate(animal, listOf(dog))
        assertContains(base, "    var currentState = when (this) {\n        is Dog -> STATE_SITTING\n        else -> -1\n    }\n        private set\n")
        assertContains(base, "    protected open fun onEveryFrameWhileSitting(deltaTimeInMilliseconds: Int) {\n    }\n")
        assertContains(base, "    companion object {\n        const val STATE_SITTING = 0\n    }\n")
        val child = generate(dog, listOf(animal))
        assertContains(child, "    override fun onEveryFrameWhileSitting(deltaTimeInMilliseconds: Int) {\n        switchState(STATE_SITTING)\n    }\n")
        assertFalse("override fun onEveryFrame(" in child)
        assertTrue("override fun onEveryFrame(" !in child)
    }

    @Test
    fun theOtherActorsStateIsCheckedThroughItsClassAndTheConstantsOfItsFamilysTopmostClass() {
        val animal = ActorTypeDefinition("Animal", states = listOf("idle"))
        val dog = ActorTypeDefinition("Dog", parent = "Animal", states = listOf("sitting"))
        val hunter = ActorTypeDefinition(
            "Hunter",
            events = listOf(
                EventDefinition(
                    EventType.EVERY_FRAME,
                    blocks = listOf(
                        BlockDefinition.WithActors("Animal"),
                        BlockDefinition.If(ConditionDefinition.InState("sitting", actorType = "Dog")),
                        log,
                        BlockDefinition.End,
                        BlockDefinition.If(ConditionDefinition.InState("sitting", isIn = false, actorType = "Dog")),
                        log,
                        BlockDefinition.End,
                        BlockDefinition.If(ConditionDefinition.InState("idle", isIn = false, actorType = "Animal")),
                        log,
                        BlockDefinition.End,
                        BlockDefinition.If(ConditionDefinition.InState("sitting", actorType = "Animal")),
                        log,
                        BlockDefinition.End,
                        BlockDefinition.End,
                    ),
                ),
                EventDefinition(
                    EventType.EVERY_FRAME,
                    blocks = listOf(
                        BlockDefinition.If(ConditionDefinition.InState("idle", actorType = "Animal")),
                        log,
                        BlockDefinition.End,
                        BlockDefinition.If(ConditionDefinition.InState("idle", isIn = false, actorType = "Animal")),
                        log,
                        BlockDefinition.End,
                    ),
                ),
            ),
        )
        val code = generate(hunter, listOf(animal, dog))
        assertContains(code, "if ((other is Dog && other.currentState == AnimalBase.STATE_SITTING)) {")
        assertContains(code, "if (!(other is Dog && other.currentState == AnimalBase.STATE_SITTING)) {")
        assertContains(code, "if (other.currentState != AnimalBase.STATE_IDLE) {")
        assertEquals(2, code.split("if (false) {").size - 1, "A state the type checked lacks, or no other Actor, is never true.")
        assertEquals(1, code.split("if (true) {").size - 1, "Without another Actor, none is in any state.")
    }

    @Test
    fun aStateOfADeletedActorTypeIsNeverTrue() {
        val animal = ActorTypeDefinition("Animal", states = listOf("idle"))
        val checks = listOf(
            BlockDefinition.If(ConditionDefinition.InState("idle", actorType = "Ghost")),
            log,
            BlockDefinition.End,
            BlockDefinition.If(ConditionDefinition.InState("idle", isIn = false, actorType = "Ghost")),
            log,
            BlockDefinition.End,
        )
        val hunter = ActorTypeDefinition(
            "Hunter",
            events = listOf(
                EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.WithActors("Animal")) + checks + BlockDefinition.End),
                EventDefinition(
                    EventType.EVERY_FRAME,
                    blocks = checks + listOf(BlockDefinition.If(ConditionDefinition.InState("idle", isIn = false, actorType = "Animal")), log, BlockDefinition.End),
                ),
            ),
        )
        val code = generate(hunter, listOf(animal))
        assertEquals(4, code.split("if (false) {").size - 1, "In a With Actors section and outside one, in it or not.")
        assertEquals(1, code.split("if (true) {").size - 1, "Without another Actor, none is in a state of a type that exists.")
    }

    @Test
    fun aChildsEventAboutAStateItsFamilyLacksOverridesNothing() {
        val animal = ActorTypeDefinition("Animal", states = listOf("idle"))
        val dog = ActorTypeDefinition(
            "Dog",
            parent = "Animal",
            events = listOf(
                EventDefinition(EventType.EVERY_FRAME, state = "chasing", blocks = listOf(log)),
                EventDefinition(EventType.STATE_STARTED, state = "chasing", blocks = listOf(log)),
                EventDefinition(EventType.STATE_STARTED, state = "idle", blocks = listOf(log)),
            ),
        )
        val child = generate(dog, listOf(animal))
        assertFalse("Chasing" in child)
        assertContains(child, "    override fun onIdleStarted() {\n")
        assertFalse("Chasing" in generate(animal, listOf(dog)))
    }

    @Test
    fun theFirstStateStartsOnlyForAnActorNothingRemovedWhileItWasAdded() {
        val code = generate(ActorTypeDefinition("Dog", states = listOf("idle"), events = listOf(EventDefinition(EventType.STATE_STARTED, state = "idle", blocks = listOf(log)))))
        assertContains(code, "if (!isRemoved) _startState()\n")
        assertFalse(Regex("\\n\\s+_startState\\(\\)\\n").containsMatchIn(code))
    }

    /**
     * A type telling the others as its state starts, through a custom Event and a custom Block, with [events] beside that.
     */
    private fun telling(vararg events: EventDefinition) = ActorTypeDefinition(
        "Dog",
        states = listOf("idle", "fleeing"),
        events = listOf(
            EventDefinition(EventType.STATE_STARTED, state = "idle", blocks = listOf(BlockDefinition.SendEvent("Barked"), BlockDefinition.CallBlock("bark"))),
            EventDefinition(EventType.CUSTOM_BLOCK, name = "bark", blocks = listOf(log)),
        ) + events,
    )

    @Test
    fun aStartedEventThatOnlyTellsOthersIsNotBoundedWhenNothingItMayRunSwitchesTheState() {
        val code = generate(telling())
        assertContains(code, "        bark()\n")
        assertContains(code, "    private fun _startState() {\n        when (currentState) {\n")
        assertFalse("Dynamic" in code)
    }

    @Test
    fun theRulesDecidingTheStateBoundNoStarts() {
        val code = generate(telling(EventDefinition(EventType.DECIDE_STATE, blocks = listOf(BlockDefinition.SwitchState("fleeing")))))
        assertContains(code, "switchState(STATE_FLEEING")
        assertFalse("_startCount" in code)
    }

    @Test
    fun aStartedEventThatTellsOthersIsBoundedWhenABlockOfItsTypeMaySwitchTheState() {
        listOf(BlockDefinition.SwitchState("fleeing"), BlockDefinition.Kotlin("println(1)")).forEach { block ->
            val code = generate(telling(EventDefinition(EventType.CUSTOM_BLOCK, name = "calm", blocks = listOf(block))))
            assertContains(code, "Dynamic")
            assertContains(code, "        if (_isStartWaiting) _startState()\n")
        }
    }

    @Test
    fun aStateThatWaitsToStartIsLoggedOnceNamingTheStatesThatSwitchAsTheyStart() {
        val dog = ActorTypeDefinition(
            "Dog",
            states = listOf("idle", "fleeing", "resting"),
            events = listOf(
                EventDefinition(EventType.STATE_STARTED, state = "resting", blocks = listOf(BlockDefinition.RemoveSelf)),
                EventDefinition(EventType.STATE_STARTED, state = "fleeing", blocks = listOf(BlockDefinition.SwitchState("idle"))),
                EventDefinition(EventType.STATE_STARTED, state = "idle", blocks = listOf(BlockDefinition.SwitchState("fleeing"))),
            ),
        )
        listOf(generate(dog), generate(dog, listOf(ActorTypeDefinition("Puppy", parent = "Dog")))).forEach { code ->
            assertContains(code, "import com.pandulapeter.kubriko.logger.Logger\n")
            assertContains(code, "            if (!_hasLoggedWaiting) {\n                _hasLoggedWaiting = true\n                Logger.log(message = \"")
            assertContains(code, "The states that may switch as they start: idle, fleeing.\", source = \"Dog\")\n")
            assertContains(code, "        const val STATE_RESTING = 2\n        private var _hasLoggedWaiting = false\n    }\n")
        }
        assertFalse("_hasLoggedWaiting" in generate(dog.copy(events = dog.events.take(1))))
    }

    @Test
    fun aStartedEventThatTellsOthersIsBoundedWhenAChildSwitchesTheState() {
        val puppy = ActorTypeDefinition("Puppy", parent = "Dog", events = listOf(EventDefinition(EventType.CUSTOM_BLOCK, name = "bark", blocks = listOf(BlockDefinition.SwitchState("fleeing")))))
        assertContains(generate(telling(), listOf(puppy)), "        if (_isStartWaiting) _startState()\n")
        assertFalse("_startCount" in generate(telling(), listOf(puppy.copy(events = emptyList()))))
    }

    private val cat = ActorTypeDefinition("Cat")
    private val fleeingDog = ActorTypeDefinition(
        "Dog",
        states = listOf("idle", "fleeing"),
        carriedActors = listOf(CarriedActor("fleeing", "scarer", "Cat")),
        events = listOf(
            EventDefinition(EventType.COLLISION, otherActorType = "Cat", blocks = listOf(BlockDefinition.SwitchState("fleeing"))),
            EventDefinition(EventType.EVERY_FRAME, state = "fleeing", blocks = listOf(BlockDefinition.MoveTowardsOther())),
            EventDefinition(EventType.STATE_ENDED, state = "fleeing", blocks = listOf(log)),
        ),
    )

    @Test
    fun aCarryingStateKeepsItsActorInAFieldThatSwitchingToItFillsFromTheOtherActor() {
        val code = generate(fleeingDog, listOf(cat))
        assertContains(code, "    private var _carriedFleeing: Cat? = null\n")
        assertContains(code, "switchState(STATE_FLEEING, other)\n")
        assertContains(code, "    private fun switchState(state: Int, carried: Actor? = null) {\n")
        assertContains(code, "        STATE_FLEEING -> carried is Cat && !carried.isRemoved\n")
        assertContains(code, "            STATE_FLEEING -> _carriedFleeing = carried as? Cat\n")
    }

    @Test
    fun theEventsOfACarryingStateTakeItsActorAsTheirOtherActorUntilItIsRemovedButItsEndingRunsAnyway() {
        val code = generate(fleeingDog, listOf(cat))
        assertContains(code, "    private fun onEveryFrameWhileFleeing(deltaTimeInMilliseconds: Int, other: Cat) {\n")
        assertContains(code, "            STATE_FLEEING -> _carriedFleeing?.takeIf { !it.isRemoved }?.let { other -> onEveryFrameWhileFleeing(deltaTimeInMilliseconds, other) }\n")
        assertContains(code, "            STATE_FLEEING -> _carriedFleeing?.let { other -> onFleeingEnded(other) }\n")
    }

    @Test
    fun anActorWhoseCarriedActorIsRemovedGoesBackToItsFirstState() {
        val code = generate(fleeingDog, listOf(cat))
        assertContains(code, "    private val _firstState = STATE_IDLE\n")
        assertContains(code, "        _carriedFleeing.let { if (it != null && it.isRemoved) switchState(_firstState) }\n")
    }

    @Test
    fun aTypeWithACarryingStateIsDynamicToNoticeItsActorRemovedEvenWithoutFrameEvents() {
        val dog = fleeingDog.copy(events = listOf(EventDefinition(EventType.STATE_STARTED, state = "fleeing", blocks = listOf(log))))
        val code = generate(dog, listOf(cat))
        assertContains(code, "Dynamic")
        assertContains(code, "_carriedFleeing.let { if (it != null && it.isRemoved) switchState(_firstState) }")
    }

    @Test
    fun switchingToACarryingStateWhereThereIsNoOtherActorBecomesAComment() {
        val dog = fleeingDog.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.SwitchState("fleeing")))))
        val code = generate(dog, listOf(cat))
        assertContains(code, "// Switching to fleeing hands it another Actor, of Cat, and there is none here.\n")
        assertFalse("switchState(STATE_FLEEING" in code)
    }

    @Test
    fun theRemovedEventOfACarryingStateRunsEvenWithItsActorRemovedToo() {
        val dog = fleeingDog.copy(events = listOf(EventDefinition(EventType.REMOVED_FROM_SCENE, state = "fleeing", blocks = listOf(BlockDefinition.MoveTowardsOther()))))
        val code = generate(dog, listOf(cat))
        assertContains(code, "            STATE_FLEEING -> _carriedFleeing?.let { other -> onRemovedFromSceneWhileFleeing(")
    }
}
