/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.played

import androidx.compose.ui.graphics.Color
import com.example.playable.generated.Bearer
import com.example.playable.generated.GeneratedActorTypes
import com.example.playable.generated.Nomad
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.logger.Logger
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull

/**
 * Creates Actors as a game's own code does (`CreatedTypes`).
 */
class CreatedActorsTest {
    private val values = mapOf(
        GeneratedActorTypes.POSITION to SceneOffset(30f.sceneUnit, 40f.sceneUnit),
        GeneratedActorTypes.STATE to "roaming",
        GeneratedActorTypes.ACTOR_NAME to "Ali",
        "value" to 5,
        "label" to "Tent",
        "isOn" to true,
        "tint" to Color.Red,
        "actorType" to "Nomad",
        "sound" to "bell",
        "music" to "night",
        "numbers" to listOf(1, 2.5f),
        "texts" to listOf("a", "b"),
    )

    @Test
    fun anActorIsCreatedReadBackAndCreatedAgainWhereItEndedUp() = playableGameTest {
        val nomad = assertIs<Nomad>(GeneratedActorTypes.create("Nomad", values))
        val asGiven = values + mapOf("value" to 5f, "numbers" to listOf(1f, 2.5f), "rests" to 0f, "roams" to 0f, "steps" to 0f)
        assertEquals(asGiven, GeneratedActorTypes.valuesOf(nomad))
        placeTogether(nomad)
        advanceFrames(50)
        assertEquals(0f to 1f, nomad.rests to nomad.roams, "Only the state it starts in starts.")
        assertEquals(30f + 50 * 1.6f, nomad.body.position.x.raw, 0.1f)
        assertEquals("Nomad", GeneratedActorTypes.nameOf(nomad))
        val kept = assertNotNull(GeneratedActorTypes.valuesOf(nomad))
        remove(nomad)
        val again = assertIs<Nomad>(GeneratedActorTypes.create("Nomad", kept))
        assertEquals(kept, GeneratedActorTypes.valuesOf(again))
        add(again)
        advanceFrames(2)
        assertEquals(2f, again.roams, "It starts its state afresh.")
        assertEquals(nomad.steps, again.steps)
    }

    @Test
    fun whatIsNotGivenIsAsInANewActor() = playableGameTest {
        val nomad = assertIs<Nomad>(GeneratedActorTypes.create("Nomad")).also { add(it) }
        advanceFrames()
        assertEquals(Nomad.STATE_RESTING, nomad.currentState)
        assertEquals(1f to SceneOffset.Zero, nomad.rests to nomad.body.position)
    }

    @Test
    fun aFamilysMemberHasWhatItInheritsAndNeverStartsCarrying() = playableGameTest {
        val tired = assertIs<Bearer>(GeneratedActorTypes.create("Bearer", mapOf("trips" to 2, "strength" to 3L, "state" to "tired")))
        assertEquals(listOf(2f, 3f, "tired"), GeneratedActorTypes.valuesOf(tired)?.let { listOf(it["trips"], it["strength"], it["state"]) })
        val carrying = assertIs<Bearer>(GeneratedActorTypes.create("Bearer", mapOf("state" to "carrying")))
        assertEquals("idle", GeneratedActorTypes.valuesOf(carrying)?.get("state"))
    }

    @Test
    fun whatCantBeCreatedIsNullAndSaidOnce() {
        fun refused(name: String, vararg values: Pair<String, Any>) = repeat(2) { assertNull(GeneratedActorTypes.create(name, mapOf(*values)), "$name $values") }
        refused("Porter")
        refused("Nobody")
        refused("Nomad", "value" to "5")
        refused("Nomad", "isOn" to 1)
        refused("Nomad", "numbers" to listOf(1, "2"))
        refused("Nomad", "texts" to "a")
        refused("Nomad", GeneratedActorTypes.POSITION to 5f)
        refused("Nomad", GeneratedActorTypes.STATE to 1)
        val said = Logger.logs.value.map { it.message }
        assertEquals(1, said.count { it == "There is no Actor type called \"Nobody\" to create." })
        assertEquals(1, said.count { it == "Nomad can't be created, since the value of its \"value\" is of the wrong kind." })
    }

    @Test
    fun aValueTheTypeNoLongerHasIsLeftOut() {
        val nomad = assertIs<Nomad>(GeneratedActorTypes.create("Nomad", mapOf("gone" to 1f, "state" to "dancing", "value" to 7f)))
        assertEquals(7f to Nomad.STATE_RESTING, nomad.value to nomad.currentState)
        assertEquals(listOf("Nomad has no \"gone\", which is left out.", "Nomad has no \"dancing\", which is left out."), Logger.logs.value.map { it.message }.filter { "gone" in it || "dancing" in it }.sortedDescending())
    }
}
