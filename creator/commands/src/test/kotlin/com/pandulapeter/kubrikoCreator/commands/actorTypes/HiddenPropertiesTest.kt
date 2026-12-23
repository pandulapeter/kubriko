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
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.blockTypesController
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.context.projectMistakes
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * A Property of a type and what its parent, or another child of it, calls the same.
 */
class HiddenPropertiesTest {
    private val explode = EventDefinition(EventType.CUSTOM_BLOCK, name = "explode", parameters = listOf(PropertyDefinition.Number("strength")))
    private val enemy = ActorTypeDefinition(name = "Enemy", events = listOf(explode))
    private val bat = ActorTypeDefinition(name = "Bat", properties = listOf(PropertyDefinition.Number("strength")))
    private val hidden = Rejection(CommandProblem.PROPERTY_IS_PARAMETER, "Enemy", "strength")

    private suspend fun TestScope.contextOf(vararg types: ActorTypeDefinition): CommandContext {
        val repository = FakeBlockTypeRepository(types.toList()).apply { storedCustomEvents["Hit"] = CustomEventDefinition("Hit", parameters = listOf(PropertyDefinition.Number("strength"))) }
        return commandContext(blockTypes = blockTypesController(repository = repository).apply { reload() })
    }

    @Test
    fun aParentHidingAPropertyOfItsNewChildIsRefusedUnlessItIsPutBack() = runTest {
        val context = contextOf(enemy, bat)
        val change = Invocation(SetParent, SetParent.Input("Bat", "Enemy"))
        assertEquals(hidden, change.validate(context))
        assertNull(change.copy(isRestoring = true).validate(context))
    }

    @Test
    fun anEventHidingAPropertyOfAnotherTypeOfTheFamilyIsRefused() = runTest {
        val context = contextOf(ActorTypeDefinition(name = "Enemy", events = listOf(EventDefinition(EventType.CUSTOM_EVENT))), bat.copy(parent = "Enemy"))
        val received = Rejection(CommandProblem.PROPERTY_IS_CUSTOM_EVENT_PARAMETER, "Enemy", "strength")
        assertEquals(received, AddEvent.validate(context, AddEvent.Input("Enemy", EventType.CUSTOM_EVENT, customEvent = "Hit")))
        assertEquals(received, SetEventCustomEvent.validate(context, SetEventCustomEvent.Input("Enemy", 0, "Hit")))
    }

    @Test
    fun aCopiedEventHidingAPropertyOfAnotherTypeOfTheFamilyIsRefusedUnlessItIsPutBack() = runTest {
        val context = contextOf(ActorTypeDefinition(name = "Enemy"), bat.copy(parent = "Enemy"))
        val copy = Invocation(InsertEvent, InsertEvent.Input("Enemy", 0, explode))
        assertEquals(hidden, copy.validate(context))
        assertNull(copy.copy(isRestoring = true).validate(context))
        val receiving = InsertEvent.Input("Enemy", 0, EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit"))
        assertEquals(Rejection(CommandProblem.PROPERTY_IS_CUSTOM_EVENT_PARAMETER, "Enemy", "strength"), InsertEvent.validate(context, receiving))
    }

    @Test
    fun whatIsHiddenAlreadyIsAMistakeSaidAtThePropertyAndStopsNoOtherChange() = runTest {
        val context = contextOf(enemy, bat.copy(parent = "Enemy"), ActorTypeDefinition(name = "Rat"))
        assertEquals(listOf(".kubriko/actors/Bat.json properties[0]" to CommandProblem.PROPERTY_IS_PARAMETER), context.projectMistakes().map { it.path + it.place to it.problem })
        assertNull(SetParent.validate(context, SetParent.Input("Rat", "Enemy")))
        assertNull(AddEvent.validate(context, AddEvent.Input("Enemy", EventType.EVERY_FRAME)))
    }

    @Test
    fun aPropertyDeclaredAgainIsSaidOfTheTypeItComesFromAlone() = runTest {
        val creature = ActorTypeDefinition(name = "Creature", properties = listOf(PropertyDefinition.Number("strength")))
        val context = contextOf(creature, bat.copy(parent = "Creature"), ActorTypeDefinition(name = "Rat", parent = "Creature", events = listOf(explode)))
        assertEquals(setOf(".kubriko/actors/Rat.json"), context.projectMistakes().map { it.path }.toSet())
    }
}
