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
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse

class ActorListsCodeTest {
    private val registry = ActorTypeCodeGenerator.generateRegistry(listOf("Wall", "Animal"), "com.example.game", baseClassNames = setOf("Animal"))

    @Test
    fun eachTypesActorsAreLookedThroughAgainOnlyOnceTheScenesChanged() {
        assertContains(
            registry,
            """
            |    @kotlin.concurrent.Volatile
            |    private var _actorsOfAnimal = kotlin.Pair<List<Actor>?, List<AnimalBase>>(null, emptyList())
            |
            |    /**
            |     * The [AnimalBase] Actors among [actors], looked through again only once they changed.
            |     */
            |    fun actorsOfAnimal(actors: List<Actor>): List<AnimalBase> {
            |        val kept = _actorsOfAnimal
            |        if (kept.first === actors) return kept.second
            |        val found = kotlin.collections.ArrayList<AnimalBase>()
            |        for (index in actors.indices) {
            |            val actor = actors[index]
            |            if (actor is AnimalBase) found.add(actor)
            |        }
            |        _actorsOfAnimal = kotlin.Pair(actors, found)
            |        return found
            |    }
            """.trimMargin(),
        )
        assertContains(registry, "    private fun _actorsAt(actors: List<Actor>, type: Int): List<Actor> = when (type) {\n        0 -> actorsOfAnimal(actors)\n        1 -> actorsOfWall(actors)\n")
    }

    @Test
    fun findingAnActorOfATypeGoesThroughItsList() {
        assertContains(registry, "        val ofType = _actorsAt(actors, type)\n        for (index in ofType.indices) {\n")
        val wall = ActorTypeDefinition("Wall")
        val ball = ActorTypeDefinition(
            "Ball",
            properties = listOf(PropertyDefinition.Number("speed", 1f)),
            events = listOf(
                EventDefinition(
                    EventType.EVERY_FRAME,
                    blocks = listOf(
                        BlockDefinition.MoveTowardsNearest(ActorTypeValue.Fixed("Wall")),
                        BlockDefinition.WithActors("Wall"),
                        BlockDefinition.End,
                        BlockDefinition.If(ConditionDefinition.Distance(ActorTypeValue.Fixed("Wall"), value = NumberValue.Fixed(5f))),
                        BlockDefinition.End,
                    ),
                ),
            ),
        )
        val types = listOf(ball, wall)
        val code = ActorTypeCodeGenerator.generateActorType(ball, "com.example.game", types.map { it.name }, actorTypes = types)
        assertContains(code, "val actors = GeneratedActorTypes.actorsOfWall(actorManager.allActors.value)")
        assertContains(code, "GeneratedActorTypes.withEvery<Wall>(GeneratedActorTypes.actorsOfWall(actorManager.allActors.value), this,")
        assertFalse("as? Wall" in code)
    }
}
