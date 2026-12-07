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
import com.pandulapeter.kubrikoCreator.actors.CarriedActor
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.MovingBlock
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import kotlin.test.Test
import kotlin.test.assertContains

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
        assertContains(generate(fleeingFrom("Goblin")), "Target.let { it == null || it.isRemoved || _walkTowards(")
        assertContains(generate(fleeingFrom("Wolf")), "// There is no other Actor here, so this Block has nowhere to go.")
    }

    @Test
    fun anActorAWalkNoLongerMovesStopsUnlessSomethingElseSetItsVelocitySince() {
        val code = generate(fleeingFrom("Goblin"))
        assertContains(code, "        _walkVelocity = if (_isWalking) GeneratedMovement.velocityTowards(body.position, x, y, speed, deltaTimeInMilliseconds) else SceneOffset.Zero\n        velocity = _walkVelocity\n")
        assertContains(code, "        if (!_hasWalked && _isWalking) {\n            _isWalking = false\n            if (velocity == _walkVelocity) velocity = SceneOffset.Zero\n        }\n")
    }
}
