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

import com.pandulapeter.kubrikoCreator.schema.Description
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class EventTypeTest {

    @Test
    fun anEventSaysWhyExactlyWhenSomeKindOfTypeCantHaveIt() {
        EventType.entries.forEach { eventType ->
            assertEquals(BlockTypeKind.entries.all(eventType::isAvailableIn), eventType.misplacedProblem == null, eventType.name)
        }
    }

    @Test
    fun theAiReadsThatOnlyARunningRoutineNeedsRestartingToStartOver() {
        val descriptor = EventType.serializer().descriptor
        val description = descriptor.getElementAnnotations(descriptor.getElementIndex("routine")).filterIsInstance<Description>().single().text
        assertTrue("one that is running goes on where it is unless the startRoutine Block restarts it" in description, description)
    }
}
