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

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CastMembersTest {
    private val person = ActorTypeDefinition("Person", isOnlyParent = true, properties = listOf(PropertyDefinition.Number("hp", 1f)))
    private val villager = ActorTypeDefinition("Villager", parent = "Person", properties = listOf(PropertyDefinition.Text("trade")))

    private fun family(vararg members: CastMemberDefinition) = ActorTypeFamily(listOf(person, villager), members.toList())

    @Test
    fun aMembersNameIsATypeNameNothingElseHas() {
        assertNull(CastMemberNaming.validate("Smith", listOf("Villager")))
        assertEquals(NameProblem.CAST_MEMBER_TAKEN, CastMemberNaming.validate("VILLAGER", listOf("Villager")))
        assertEquals("Hero3", CastMemberNaming.freeName("Hero", listOf("hero", "Hero2")))
        listOf("", "old smith", "GeneratedCastMember").forEach { assertEquals(false, CastMemberNaming.isValid(it), it) }
    }

    @Test
    fun onlyMembersOfTypesWithActorsAreInTheGame() {
        val smith = CastMemberDefinition("Smith", "Villager")
        val cast = family(smith, CastMemberDefinition("Nobody"), CastMemberDefinition("Ghost", "Deleted"), CastMemberDefinition("Someone", "Person"), CastMemberDefinition("Person", "Villager")).cast
        assertEquals(mapOf("Smith" to smith), cast)
    }

    @Test
    fun aMemberKeepsTheValuesItsTypeHasPropertiesForInheritedOnesToo() {
        val hp = PropertyDefinition.Number("hp", 9f)
        val trade = PropertyDefinition.Text("trade", "iron")
        val smith = CastMemberDefinition("Smith", "Villager", values = listOf(hp, PropertyDefinition.Number("trade", 3f), trade, PropertyDefinition.Toggle("isGone")))
        assertEquals(listOf(hp, trade), family(smith).cast.getValue("Smith").values)
    }

    @Test
    fun aFamilyKnowsTheTypeAMembersActorIsOf() {
        val family = family(CastMemberDefinition("Smith", "Villager"))
        assertEquals(listOf("Villager", "Villager", null), listOf("Smith", "Villager", "Baker").map(family::actorTypeOf))
        assertEquals(setOf("Villager", "Smith"), family.namesOfActorsOf(setOf("Villager")))
        assertEquals(setOf("Person"), family.namesOfActorsOf(setOf("Person")))
    }
}
