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
import kotlin.test.assertNotEquals

class DefinitionSetsTest {
    private val hit = CustomEventDefinition("Hit")
    private val wobble = EventDefinition(EventType.CUSTOM_BLOCK, name = "wobble")

    @Test
    fun eachKindHasItsOwnDefinitions() {
        val sets = DefinitionSets.EMPTY.with(DefinitionKinds.CUSTOM_EVENTS, listOf(hit)).with(DefinitionKinds.PROJECT_BLOCKS, listOf(wobble))
        assertEquals(listOf(hit), sets[DefinitionKinds.CUSTOM_EVENTS])
        assertEquals(listOf(wobble), sets[DefinitionKinds.PROJECT_BLOCKS])
        assertEquals(emptyList(), DefinitionSets.EMPTY[DefinitionKinds.CUSTOM_EVENTS])
    }

    @Test
    fun setsOfTheSameDefinitionsAreEqualHoweverTheyWereMade() {
        val events = DefinitionSets.EMPTY.with(DefinitionKinds.CUSTOM_EVENTS, listOf(hit))
        assertEquals(events, events.with(DefinitionKinds.PROJECT_BLOCKS, emptyList()))
        assertEquals(events, events.with(DefinitionKinds.PROJECT_BLOCKS, listOf(wobble)).with(DefinitionKinds.PROJECT_BLOCKS, emptyList()))
        assertEquals(events.hashCode(), events.with(DefinitionKinds.PROJECT_BLOCKS, emptyList()).hashCode())
        assertNotEquals(events, events.with(DefinitionKinds.CUSTOM_EVENTS, listOf(CustomEventDefinition("Won"))))
    }
}
