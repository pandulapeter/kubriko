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

class MovingCodeTest {
    private val goblin = ActorTypeDefinition("Goblin")

    private fun generate(definition: ActorTypeDefinition) = ActorTypeCodeGenerator.generateActorType(
        definition,
        "com.example.game",
        actorTypes = listOf(definition, goblin),
        knownActorTypeNames = listOf(definition.name, "Goblin"),
    )

    private fun fleeingFrom(actorType: String) = ActorTypeDefinition(
        "Villager",
        states = listOf("idle", "fleeing"),
        carriedActors = listOf(CarriedActor("fleeing", actorType = actorType)),
        events = listOf(EventDefinition(EventType.STATE_ROUTINE, state = "fleeing", blocks = listOf(MovingBlock.WalkTo(PlaceValue.Other)))),
    )

    @Test
    fun theOtherActorIsFollowedUntilRemovedAndOneOfATypeNoBlockKnowsIsNowhere() {
        assertContains(generate(fleeingFrom("Goblin")), "Target.let { _target -> _target == null || _target.isRemoved || _walkTowards(")
        assertContains(generate(fleeingFrom("Wolf")), "// There is no other Actor here, so this Block has nowhere to go.")
    }

    @Test
    fun anActorAWalkNoLongerMovesStopsUnlessSomethingElseSetItsVelocitySince() {
        val code = generate(fleeingFrom("Goblin"))
        assertContains(code, "        _walkVelocity = if (_isWalking) GeneratedMovement.velocityTowards(body.position, x, y, speed, deltaTimeInMilliseconds) else SceneOffset.Zero\n        velocity = _walkVelocity\n")
        assertContains(code, "        if (!_hasWalked && _isWalking) {\n            _isWalking = false\n            if (velocity == _walkVelocity) velocity = SceneOffset.Zero\n        }\n")
    }

    @Test
    fun aPropertyNamedItIsReadInsideTheLambdasFollowingAnActor() {
        val speed = NumberValue.Property("it")
        val code = generate(
            ActorTypeDefinition(
                "Villager",
                states = listOf("idle"),
                properties = listOf(PropertyDefinition.Number("it")),
                events = listOf(
                    EventDefinition(
                        EventType.STATE_ROUTINE,
                        state = "idle",
                        blocks = listOf(
                            MovingBlock.WalkTo(PlaceValue.Nearest("Goblin"), speed = speed),
                            MovingBlock.Wander(PlaceValue.Nearest("Goblin"), speed = speed),
                            MovingBlock.Follow(PlaceValue.Nearest("Goblin"), speed = speed),
                        ),
                    ),
                ),
            ),
        )
        assertFalse("{ it" in code.substringAfter("class Villager"), "A lambda's implicit parameter would hide the Property.")
        assertContains(code, "_walkTowards(_target.body.position.x.raw, _target.body.position.y.raw, it, deltaTimeInMilliseconds)")
    }

    private fun routineOf(vararg blocks: BlockDefinition) = generate(
        ActorTypeDefinition("Villager", states = listOf("idle"), events = listOf(EventDefinition(EventType.STATE_ROUTINE, state = "idle", blocks = blocks.toList()))),
    )

    @Test
    fun keepingADistanceFromAPointNeverEndsSoNothingAfterItRuns() {
        val code = routineOf(MovingBlock.Follow(PlaceValue.Start), BlockDefinition.Log("After"))
        assertContains(code, "_keepDistance(_routineWhileIdleWalk0X, _routineWhileIdleWalk0Y, 50f, 150f, deltaTimeInMilliseconds, false)\n                    return\n                }\n                2 -> {")
        assertFalse("_walkTowards" in code, "Nothing walks, so the class has no walking step.")
    }

    @Test
    fun keepingAwayFromAnActorEndsOnceItIsRemoved() {
        val code = routineOf(MovingBlock.KeepAway(PlaceValue.Nearest("Goblin")), BlockDefinition.Log("After"))
        assertContains(code, "Walk0Target?.takeUnless { _target -> _target.isRemoved }?.let { _target ->\n                        _keepDistance(_target.body.position.x.raw, _target.body.position.y.raw, 200f, 150f, deltaTimeInMilliseconds, true)\n                        return\n                    }\n                    _hasLostActor = true\n                    _routineWhileIdleWalk0Target = null\n")
    }

    @Test
    fun aWanderPausesThenChoosesAPointAroundThePlaceAndWalksThereForever() {
        val code = routineOf(MovingBlock.Wander(distance = NumberValue.Fixed(80f), pauseSeconds = NumberValue.Fixed(2f)), BlockDefinition.Log("After"))
        assertContains(
            code,
            """
                1 -> {
                    if (_routineWhileIdleWalk0Pause > 0) {
                        _routineWhileIdleWalk0Pause -= deltaTimeInMilliseconds
                        if (_routineWhileIdleWalk0Pause > 0) return
                    }
                    if (_routineWhileIdleWalk0ToX.isNaN()) {
                        val _reach = GeneratedMovement.reachWithin(80f, KubrikoWiring.random.nextFloat())
                        val _angle = KubrikoWiring.random.nextFloat() * 6.2831855f
                        _routineWhileIdleWalk0ToX = _routineWhileIdleWalk0X + kotlin.math.cos(_angle) * _reach
                        _routineWhileIdleWalk0ToY = _routineWhileIdleWalk0Y + kotlin.math.sin(_angle) * _reach
                    }
                    if (_walkTowards(_routineWhileIdleWalk0ToX, _routineWhileIdleWalk0ToY, 100f, deltaTimeInMilliseconds)) {
                        _routineWhileIdleWalk0ToX = Float.NaN
                        _routineWhileIdleWalk0Pause = 2000
                    }
                    return
                }
                2 -> {
            """.trimIndent().prependIndent("                "),
        )
        assertContains(code, "_routineWhileIdleWalk0ToX = Float.NaN\n                    _routineWhileIdleWalk0Pause = 0\n")
    }

    @Test
    fun turningTowardsAPlaceEndsOnceTheActorFacesItWithoutWalkingOrItsVelocity() {
        val code = routineOf(MovingBlock.TurnTowards(PlaceValue.Point(), speed = NumberValue.Fixed(90f)), BlockDefinition.Log("After"))
        assertContains(code, "if (!_turnTowards(_routineWhileIdleWalk0X, _routineWhileIdleWalk0Y, 90f, deltaTimeInMilliseconds)) return\n")
        assertContains(code, "        body.rotation = GeneratedMovement.rotationTowards(body.rotation, body.position, x, y, speed, deltaTimeInMilliseconds)\n")
        assertFalse("_hasWalked" in code, "Turning leaves the velocity alone.")
    }

    @Test
    fun aPatrolWalksToEachPlaceInTurnLettingGoOfEachActorReachedPassingOverOnesThatAreNowhereAndNeverEnds() {
        val code = routineOf(MovingBlock.Patrol(listOf(PlaceValue.Start, PlaceValue.Nearest(), PlaceValue.Nearest("Goblin"))), BlockDefinition.Log("After"))
        assertContains(
            code,
            """
                0 -> {
                    _routineWhileIdleWalk0Leg = 0
                    _routineWhileIdleWalk0Place0X = _start.x.raw
                    _routineWhileIdleWalk0Place0Y = _start.y.raw
                    if (_run != _routineRun || isRemoved) return
                    _routineStep = 1
                    continue
                }
                1 -> {
                    val _hasArrived = when (_routineWhileIdleWalk0Leg) {
                        0 -> _walkTowards(_routineWhileIdleWalk0Place0X, _routineWhileIdleWalk0Place0Y, 100f, deltaTimeInMilliseconds)
                        1 -> true
                        2 -> _routineWhileIdleWalk0Place2Target.let { _target -> _target == null || _target.isRemoved || _walkTowards(_target.body.position.x.raw, _target.body.position.y.raw, 100f, deltaTimeInMilliseconds) }
                        else -> true
                    }
                    if (!_hasArrived) return
                    when (_routineWhileIdleWalk0Leg) {
                        2 -> _routineWhileIdleWalk0Place2Target = null
                    }
                    _routineWhileIdleWalk0Leg = (_routineWhileIdleWalk0Leg + 1) % 3
                    when (_routineWhileIdleWalk0Leg) {
                        0 -> {
                            _routineWhileIdleWalk0Place0X = _start.x.raw
                            _routineWhileIdleWalk0Place0Y = _start.y.raw
                        }
                        2 -> {
                            _routineWhileIdleWalk0Place2Target = GeneratedActorTypes.nearestActiveOf(_actorsOfType("Goblin"), "Goblin", this) as? Goblin
                        }
                    }
                    return
                }
                2 -> {
            """.trimIndent().prependIndent("                "),
        )
        assertContains(routineOf(MovingBlock.Patrol(emptyList()), BlockDefinition.Log("After")), "// Add places for this Block to patrol through.")
    }

    @Test
    fun slowingToAStopWaitsUntilTheActorStandsStill() {
        val code = routineOf(MovingBlock.SlowToStop(NumberValue.Fixed(50f)), BlockDefinition.Log("After"))
        assertContains(code, "velocity = GeneratedMovement.slowedDown(velocity, 50f, deltaTimeInMilliseconds)\n                    if (!GeneratedMovement.isStill(velocity)) return\n")
        assertFalse("_hasWalked" in code)
    }

    @Test
    fun theBlocksGoingAfterAnActorNoteWhetherItWasGoneAsTheyEnd() {
        val walking = routineOf(MovingBlock.WalkTo(PlaceValue.Nearest("Goblin")), BlockDefinition.Log("After"))
        assertContains(walking, "_hasLostActor = _routineWhileIdleWalk0Target.let { _target -> _target == null || _target.isRemoved }\n")
        assertContains(walking, "private var _hasLostActor = false")
        assertContains(routineOf(MovingBlock.Wander(PlaceValue.Nearest("Goblin")), BlockDefinition.Log("After")), "_hasLostActor = true\n")
        val toAPoint = routineOf(MovingBlock.WalkTo(PlaceValue.Start), BlockDefinition.Log("After"))
        assertFalse("_hasLostActor" in toAPoint, "Only an Actor can be gone.")
    }

    @Test
    fun aMarkerIsFoundByItsNameAsTheBlockStartsAndFollowedUntilItIsGone() {
        val code = routineOf(MovingBlock.Follow(PlaceValue.Marker(TextValue.Fixed("exit"))), BlockDefinition.Log("After"))
        assertContains(code, "private var _routineWhileIdleWalk0Target: SceneMarker? = null")
        assertContains(code, "_routineWhileIdleWalk0Target = SceneMarker.nearest(_actorLists.of<SceneMarker>(\"SceneMarker\"), \"exit\", body.position.x.raw, body.position.y.raw)")
        assertContains(code, "Walk0Target?.takeUnless { _target -> _target.isRemoved }?.let { _target ->")
        assertContains(code, "_hasLostActor = true\n", message = "Following a Marker ends, as one of another name, or none, is nowhere.")
    }

    @Test
    fun aMarkerNamedByAPropertyReadsItAndOneWithoutANameIsNowhere() {
        val named = ActorTypeDefinition(
            "Villager",
            states = listOf("idle"),
            properties = listOf(PropertyDefinition.Text("home")),
            events = listOf(EventDefinition(EventType.STATE_ROUTINE, state = "idle", blocks = listOf(MovingBlock.WalkTo(PlaceValue.Marker(TextValue.Property("home")))))),
        )
        assertContains(generate(named), "SceneMarker.nearest(_actorLists.of<SceneMarker>(\"SceneMarker\"), home, ")
        val unnamed = routineOf(MovingBlock.WalkTo(PlaceValue.Marker()))
        assertContains(unnamed, "// Name a Marker for this Block.")
        assertFalse("SceneMarker" in unnamed.substringAfter("class Villager"), "Nothing looks for a Marker.")
    }

    @Test
    fun theConditionReadsWhatTheLastOneNoted() {
        val code = routineOf(TimeBlock.WaitUntil(ConditionDefinition.LostActor(isLost = false)), BlockDefinition.Log("After"))
        assertContains(code, "private var _hasLostActor = false")
        assertContains(code, "!_hasLostActor")
    }

    @Test
    fun theMovementCapIsTheSameInTheUpdateAndInGeneratedMovement() {
        val movement = checkNotNull(MovingCodeTest::class.java.getResource("/codegen/GeneratedMovement.kt")).readText()
        val step = checkNotNull(Regex("""MAXIMUM_STEP_IN_MILLISECONDS = (\d+)""").find(movement)).groupValues[1]
        val update = checkNotNull(Regex("""coerceAtMost\((\d+)\)""").find(ActorClassCode.MOVEMENT_LINE)).groupValues[1]
        assertEquals("100", step)
        assertEquals(step, update)
    }
}
