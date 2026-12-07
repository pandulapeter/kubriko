/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PlaceValue
import com.pandulapeter.kubrikoCreator.actors.PlacementProblem
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.SceneEdge
import com.pandulapeter.kubrikoCreator.actors.TextValue
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * A place given to a hand-written function: where each kind of place is there, and the edges a point takes.
 */
class PlaceValidationTest {
    private val goblin = ActorTypeDefinition(name = "Goblin")
    private val game = ManagerTypeDefinition(name = "Game")
    private val look = KotlinWord("game.look", receiver = null, path = "Words.kt", parameters = listOf(KotlinWord.Parameter(PropertyDefinition.Place("at"), "SceneOffset")), sentence = "Look at {at}")

    private fun validate(place: PlaceValue, definition: com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition = goblin, eventType: EventType = EventType.EVERY_FRAME) = validateEvent(
        EventDefinition(eventType, otherActorType = "Goblin".takeIf { eventType == EventType.COLLISION }, blocks = listOf(BlockDefinition.CallBlock("game.look", arguments = listOf(BlockArgument.Place("at", place))))),
        BlockScope.of(definition, listOf(goblin, game), words = listOf(look)),
    )

    @Test
    fun anActorTypeTakesEveryPlaceAndTheOtherActorWhereThereIsOne() {
        listOf(PlaceValue.Point(), PlaceValue.Start, PlaceValue.Nearest("Goblin")).forEach { assertNull(validate(it), "$it") }
        assertNull(validate(PlaceValue.Other, eventType = EventType.COLLISION))
        assertEquals(Rejection(PlacementProblem.PLACE_OTHER_WITHOUT_OTHER), validate(PlaceValue.Other))
    }

    @Test
    fun aManagerTypeHasNoPlaceItStartedAndNoNearestActor() {
        assertNull(validate(PlaceValue.Point(), game))
        assertEquals(Rejection(PlacementProblem.PLACE_IN_MANAGER_TYPE), validate(PlaceValue.Start, game))
        assertEquals(Rejection(PlacementProblem.PLACE_IN_MANAGER_TYPE), validate(PlaceValue.Nearest("Goblin"), game))
        assertEquals(Rejection(PlacementProblem.PLACE_IN_MANAGER_TYPE), validate(PlaceValue.Marker(TextValue.Fixed("exit")), game))
        assertNull(validate(PlaceValue.Marker(TextValue.Fixed("exit"))))
    }

    @Test
    fun aPointsNumbersTakeOnlyTheEdgesAlongTheirAxes() {
        assertNull(validate(PlaceValue.Point(NumberValue.Edge(SceneEdge.LEFT), NumberValue.Edge(SceneEdge.BOTTOM))))
        assertEquals(Rejection(CommandProblem.NUMBER_EDGE_ACROSS), validate(PlaceValue.Point(NumberValue.Edge(SceneEdge.TOP))))
    }
}
