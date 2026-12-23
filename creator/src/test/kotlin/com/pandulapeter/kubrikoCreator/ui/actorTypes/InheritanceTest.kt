/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InheritanceTest {
    private val enemy = ActorTypeDefinition(
        name = "Enemy",
        properties = listOf(PropertyDefinition.Number("hp"), PropertyDefinition.Text("cry")),
        events = listOf(EventDefinition(EventType.EVERY_FRAME), EventDefinition(EventType.ADDED_TO_SCENE)),
    )
    private val bat = ActorTypeDefinition(name = "Bat", parent = "Enemy", properties = listOf(PropertyDefinition.Number("hp", 5f)), events = listOf(EventDefinition(EventType.EVERY_FRAME)))
    private val vampire = ActorTypeDefinition(name = "Vampire", parent = "Bat")
    private val game = ManagerTypeDefinition(name = "Game")
    private val types = listOf(enemy, bat, vampire, game)

    @Test
    fun aChildSeesWhatItInheritsAndDoesNotReplace() {
        assertEquals(
            Inheritance(
                properties = listOf(InheritedProperty(PropertyDefinition.Number("hp", 5f), "Enemy", hasOwnValue = true), InheritedProperty(PropertyDefinition.Text("cry"), "Enemy")),
                events = listOf(EventDefinition(EventType.ADDED_TO_SCENE)),
                replacedTriggers = setOf(EventDefinition(EventType.EVERY_FRAME).trigger),
                parentChoices = listOf("Enemy"),
                children = listOf("Vampire"),
            ),
            Inheritance.of(bat, types),
        )
    }

    @Test
    fun anEventSaysThatItReplacesTheParentsUnlessOneOfItsKindRunsIt() {
        val everyFrame = EventDefinition(EventType.EVERY_FRAME)
        val replaced = setOf(everyFrame.trigger)
        assertTrue(listOf(everyFrame).isInsteadOfParents(everyFrame.trigger, replaced))
        assertFalse(listOf(everyFrame, everyFrame.copy(blocks = listOf(BlockDefinition.RunParentEvent))).isInsteadOfParents(everyFrame.trigger, replaced))
        assertFalse(listOf(everyFrame).isInsteadOfParents(everyFrame.trigger, emptySet()))
    }

    @Test
    fun eachInheritedPropertyIsOwnedByTheNearestAncestorDeclaringIt() =
        assertEquals(mapOf("hp" to "Bat", "cry" to "Enemy"), Inheritance.of(vampire, types).properties.associate { it.property.name to it.owner })

    @Test
    fun aPropertyOfAnotherKindIsTheTypesOwn() {
        val odd = bat.copy(properties = listOf(PropertyDefinition.Text("hp")))
        assertEquals(listOf("cry"), Inheritance.of(odd, listOf(enemy, odd)).properties.map { it.property.name })
    }

    @Test
    fun aTypeCanNotInheritFromItselfOrItsDescendants() {
        assertEquals(emptyList(), Inheritance.of(enemy, types).parentChoices)
        assertEquals(listOf("Enemy", "Bat"), Inheritance.of(vampire, types).parentChoices)
        assertEquals(Inheritance(), Inheritance.of(game, types))
    }

    @Test
    fun aSharedFamilyGivesTheSameInheritance() {
        val family = ActorTypeFamily(types.filterIsInstance<ActorTypeDefinition>())
        types.forEach { assertEquals(Inheritance.of(it, types), Inheritance.of(it, types, family = family)) }
    }

    @Test
    fun onlyDirectChildrenAreListedInAlphabeticalOrder() {
        val ghost = ActorTypeDefinition(name = "Ghost", parent = "Enemy")
        assertEquals(listOf("Bat", "Ghost"), Inheritance.of(enemy, types + ghost).children)
        assertEquals(emptyList(), Inheritance.of(vampire, types).children)
    }
}
