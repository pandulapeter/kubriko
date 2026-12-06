/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KeyChoice
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import kotlin.test.Test
import kotlin.test.assertEquals

class EventNotationTest {

    @Test
    fun everyEventHasALineOfItsOwn() {
        val lines = EventType.entries.map { EventNotation.of(EventDefinition(it)) }
        assertEquals(lines.size, lines.toSet().size, lines.joinToString("\n"))
    }

    @Test
    fun eventsReadAsTheEditorShowsThem() {
        assertEquals("When it collides with Brick", EventNotation.of(EventDefinition(EventType.COLLISION, otherActorType = "Brick")))
        assertEquals("When Spacebar is released", EventNotation.of(EventDefinition(EventType.KEY_RELEASED, key = KeyChoice.SPACE)))
        assertEquals("When an Actor of (none) is added", EventNotation.of(EventDefinition(EventType.ACTOR_ADDED)))
        assertEquals("When Timer (none) finishes", EventNotation.of(EventDefinition(EventType.TIMER_FINISHED)))
        assertEquals("Decide the state, group danger", EventNotation.of(EventDefinition(EventType.DECIDE_STATE, group = "danger")))
        assertEquals("Every frame", EventNotation.of(EventDefinition(EventType.EVERY_FRAME, group = "danger")))
        assertEquals(
            "Custom Block explode taking strength (number, 2.5 if left out), label (text, \"a \\\"b\\\"\" if left out)",
            EventNotation.of(
                EventDefinition(EventType.CUSTOM_BLOCK, name = "explode", parameters = listOf(PropertyDefinition.Number("strength", 2.5f), PropertyDefinition.Text("label", "a \"b\""))),
            ),
        )
        assertEquals("Custom Event Hit, taking power (number, 3 if left out)", EventNotation.of(CustomEventDefinition("Hit", parameters = listOf(PropertyDefinition.Number("power", 3f)))))
    }
}
