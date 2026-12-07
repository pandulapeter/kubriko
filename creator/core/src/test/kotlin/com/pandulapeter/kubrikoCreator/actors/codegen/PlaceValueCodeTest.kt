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
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.OtherActor
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import com.pandulapeter.kubrikoCreator.actors.TextValue
import kotlin.test.Test
import kotlin.test.assertEquals

class PlaceValueCodeTest {
    private val goblin = ActorTypeDefinition(name = "Goblin")
    private val game = ManagerTypeDefinition(name = "Game")
    private val actor = BlockScope.of(goblin, listOf(goblin, game))
    private val manager = BlockScope.of(game, listOf(goblin, game))

    @Test
    fun aPlaceIsAPointWorkedOutWhereTheCallRuns() {
        assertEquals("SceneOffset(2f.sceneUnit, 3f.sceneUnit)", PlaceValueCode.offset(PlaceValue.Point(NumberValue.Fixed(2f), NumberValue.Fixed(3f)), actor))
        assertEquals("_start", PlaceValueCode.offset(PlaceValue.Start, actor))
        assertEquals(
            "GeneratedActorTypes.nearestActiveOf(_actorsOfType(\"Goblin\"), \"Goblin\", this).let { if (it == null) body.position else it.body.position }",
            PlaceValueCode.offset(PlaceValue.Nearest("Goblin"), actor),
        )
        assertEquals(setOf(BlockNeed.START_PLACE) + ActorTypeValueCode.needs, PlaceValueCode.needsOf(listOf(PlaceValue.Start, PlaceValue.Nearest("Goblin")), actor))
        assertEquals(
            "SceneMarker.nearest(_actorLists.of<SceneMarker>(\"SceneMarker\"), \"exit\", body.position.x.raw, body.position.y.raw).let { if (it == null) body.position else it.body.position }",
            PlaceValueCode.offset(PlaceValue.Marker(TextValue.Fixed("exit")), actor),
        )
        assertEquals(setOf(BlockNeed.ACTOR_LISTS), PlaceValueCode.needsOf(listOf(PlaceValue.Marker(TextValue.Fixed("exit"))), actor))
    }

    @Test
    fun aPlaceThatIsNowhereIsWhereTheActorIsOrTheOriginInAManagerType() {
        listOf(PlaceValue.Nearest(), PlaceValue.Nearest("Orc"), PlaceValue.Other, PlaceValue.Marker()).forEach { assertEquals("body.position", PlaceValueCode.offset(it, actor), "$it") }
        listOf(PlaceValue.Start, PlaceValue.Nearest("Goblin"), PlaceValue.Other, PlaceValue.Marker(TextValue.Fixed("exit"))).forEach { assertEquals("SceneOffset.Zero", PlaceValueCode.offset(it, manager), "$it") }
        assertEquals(emptySet(), PlaceValueCode.needsOf(listOf(PlaceValue.Start, PlaceValue.Nearest("Goblin"), PlaceValue.Nearest("Orc")), manager))
        assertEquals(emptySet(), PlaceValueCode.needsOf(listOf(PlaceValue.Nearest("Orc")), actor))
        assertEquals("other.body.position", PlaceValueCode.offset(PlaceValue.Other, actor.copy(otherActor = OtherActor("Goblin"))))
        assertEquals(
            "other.let { if (it is ${ActorTypeValueCode.POSITIONABLE}) it.body.position else body.position }",
            PlaceValueCode.offset(PlaceValue.Other, actor.copy(otherActor = OtherActor(null))),
            "The sender of a custom Event of any type is any Actor.",
        )
    }
}
