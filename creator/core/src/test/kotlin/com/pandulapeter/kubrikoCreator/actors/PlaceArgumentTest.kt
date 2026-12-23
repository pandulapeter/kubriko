/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

import com.pandulapeter.kubrikoCreator.actors.store.KotlinSource
import com.pandulapeter.kubrikoCreator.actors.store.KotlinWordReader
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * A place given to a hand-written function taking a `SceneOffset`: how it is read, and what renaming the Actor type a place
 * names does to it.
 */
class PlaceArgumentTest {

    @Test
    fun aSceneOffsetParameterIsAPlaceAndOneWithADefaultMayBeLeftToIt() {
        val word = KotlinWordReader.read(
            KotlinSource("package game\n\nimport com.pandulapeter.kubriko.types.SceneOffset\n\n@BlockSentence(\"Look at {at}\")\nfun look(at: SceneOffset, from: SceneOffset = SceneOffset.Zero) {}"),
            "Words.kt",
        ).single()
        assertEquals(listOf(PropertyDefinition.Place("at"), PropertyDefinition.Place("from")), word.parameters.map { it.definition })
        assertTrue(word.hasOwnDefaultFor("from"))
        assertEquals(BlockArgument.Place("at"), BlockArgument.defaultOf(PropertyDefinition.Place("at")))
    }

    @Test
    fun aClassOfTheGamesOwnCalledSceneOffsetIsNoPlaceAndNeitherIsAnEventsParameter() {
        val ownClass = "package game\n\nclass SceneOffset\n\n@BlockSentence(\"Look at {at}\")\nfun look(at: SceneOffset) {}"
        assertEquals(emptyList(), KotlinWordReader.read(KotlinSource(ownClass), "Words.kt"))
        val event = "package game\n\nimport com.pandulapeter.kubriko.types.SceneOffset\n\nopen class Guard {\n    @EventSentence(\"When it hears a sound at {at}\")\n    open fun onHeard(at: SceneOffset) {}\n}"
        assertEquals(emptyList(), KotlinWordReader.read(KotlinSource(event), "Words.kt").filter { it.isEvent })
    }

    @Test
    fun aMarkerIsNamedByATextValueWhichPropertyRenamesAndDeletesReach() {
        val walk = MovingBlock.WalkTo(PlaceValue.Marker(TextValue.Property("home")))
        assertEquals("""{"type":"marker","name":"exit"}""", Json.encodeToString<PlaceValue>(PlaceValue.Marker(TextValue.Fixed("exit"))))
        assertEquals(PlaceValue.Marker(TextValue.Fixed("exit")), Json.decodeFromString<PlaceValue>("""{"type":"marker","name":"exit"}"""))
        assertEquals(listOf("home"), walk.values.propertyReferences.map { it.name })
        assertEquals(MovingBlock.WalkTo(PlaceValue.Marker(TextValue.Property("house"))), walk.withPropertyRenamed("home", "house"))
    }

    @Test
    fun renamingTheActorTypeAPlaceNamesReachesTheArgumentInACallAndInAConditionReadingAResult() {
        val place = BlockArgument.Place("at", PlaceValue.Nearest("Goblin"))
        val call = BlockDefinition.CallBlock("game.look", arguments = listOf(place))
        val check = BlockDefinition.If(ConditionDefinition.Result("game.isNear", arguments = listOf(place)))
        assertEquals(listOf("Goblin"), call.nameUses.filter { it.kind == NamedKind.TYPE }.map { it.name })
        assertEquals(listOf("Goblin"), check.nameUses.filter { it.kind == NamedKind.TYPE }.map { it.name })
        val renamed = BlockArgument.Place("at", PlaceValue.Nearest("Orc"))
        assertEquals(call.copy(arguments = listOf(renamed)), call.withNames(renaming(NamedKind.TYPE, "Goblin", "Orc")))
        assertEquals(BlockDefinition.If(ConditionDefinition.Result("game.isNear", arguments = listOf(renamed))), check.withNames(renaming(NamedKind.TYPE, "Goblin", "Orc")))
    }
}
