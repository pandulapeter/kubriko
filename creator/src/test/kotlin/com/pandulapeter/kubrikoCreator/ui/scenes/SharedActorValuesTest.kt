/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.scenes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneMarkerCode
import com.pandulapeter.kubrikoCreator.sceneRuntime.ActorBodyValues
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class SharedActorValuesTest {
    private val family = ActorTypeFamily(
        listOf(
            ActorTypeDefinition("Brick", color = 0xFFAA0000, properties = listOf(PropertyDefinition.Number("hits", 1f), PropertyDefinition.Text("label"), PropertyDefinition.Number("bonus"))),
            ActorTypeDefinition("Door", color = 0xFF00AA00, properties = listOf(PropertyDefinition.Number("hits", 3f), PropertyDefinition.Toggle("label"))),
            ActorTypeDefinition("Coin", sprite = "coin.png"),
        ),
        cast = listOf(CastMemberDefinition("Cornerstone", "Brick", values = listOf(PropertyDefinition.Number("hits", 9f)))),
    )

    private fun shared(vararg actors: SelectedActor) = SharedActorValues.of(actors.toList(), family)

    private fun box(x: Float = 0f, y: Float = 0f, width: Float = 10f, height: Float = 20f) = ActorBodyValues(x, y, size = width to height)

    private fun actor(typeId: String, state: String = "{}", body: ActorBodyValues? = box()) = SelectedActor(SceneActorEntry(typeId, state, "$typeId$state"), body)

    @Test
    fun whatTheActorsAgreeOnIsShownAndWhatTheyDontIsMixed() {
        val values = shared(actor("Brick", body = box(x = 5f, y = 1f, width = 10f)), actor("Brick", body = box(x = 5f, y = 2f, width = 30f)))
        assertEquals(SharedActorValues.Position(x = SharedValue(5f), y = SharedValue(null)), values.position)
        assertEquals(SharedValue(null), values.box?.width)
        assertEquals(SharedValue(20f), values.box?.height)
        assertEquals(SharedValue(1f), values.box?.scaleVertical)
    }

    @Test
    fun whatAMemberOfTheCastHasOfItsOwnIsLeftOut() {
        val values = shared(actor("Brick"), actor("Brick", """{"castMember":"Cornerstone"}"""))
        assertEquals(listOf("label", "bonus"), values.properties.map { it.definition.name })
    }

    @Test
    fun negativeZeroIsTheSameAsZero() {
        assertEquals(SharedValue(0f), shared(actor("Brick", body = box(x = -0f)), actor("Brick", body = box(x = 0f))).position?.x)
    }

    @Test
    fun aFieldOneActorLacksIsLeftOut() {
        val values = shared(actor("Brick"), actor(SceneMarkerCode.NAME, body = ActorBodyValues(0f, 4f)))
        assertEquals(SharedValue(null), values.position?.y)
        assertNull(values.box)
        assertNull(values.color)
        assertEquals(emptyList(), values.properties)
        assertNull(shared(actor("Brick"), actor("Brick", body = null)).position, "One that couldn't be created is nowhere.")
    }

    @Test
    fun colorsAreSharedOnlyByTypesThatShowThem() {
        assertEquals(SharedValue(0xFFAA0000), shared(actor("Brick"), actor("Brick", """{"label":"a"}""")).color)
        assertEquals(SharedValue(null), shared(actor("Brick"), actor("Door")).color)
        assertNull(shared(actor("Brick"), actor("Coin")).color)
    }

    @Test
    fun propertiesAreSharedByNameAndKindAndComparedByTheValueEachActorHas() {
        assertEquals(
            listOf(SharedActorValues.Property(PropertyDefinition.Number("hits", 1f), isMixed = true)),
            shared(actor("Brick"), actor("Door")).properties,
        )
        assertEquals(
            listOf(SharedActorValues.Property(PropertyDefinition.Number("hits", 3f), isMixed = false)),
            shared(actor("Brick", """{"hits":3}"""), actor("Door")).properties,
        )
        assertEquals(listOf("hits" to true, "label" to false, "bonus" to false), shared(actor("Brick", """{"hits":2.0}"""), actor("Brick")).properties.map { it.definition.name to it.isMixed })
    }

    @Test
    fun typesWrittenByHandShareOnlyTheirBodies() {
        val values = shared(actor("Spawner", """{"rate":5}"""), actor("Spawner", """{"rate":5}"""))
        assertEquals(SharedValue(10f), values.box?.width)
        assertNull(values.color)
        assertEquals(emptyList(), values.properties)
    }
}
