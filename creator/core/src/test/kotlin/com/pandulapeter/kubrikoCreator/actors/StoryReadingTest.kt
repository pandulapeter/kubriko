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

class StoryReadingTest {

    @Test
    fun whatTheGameTellsIsReadByStoryline() {
        val values = mapOf(
            "beat/Village" to "GetBread",
            "fact/Village/loaves" to "2",
            "fact/Village/hasKey" to "false",
            "beat/VillageAtNight" to "-",
            "fact/VillageAtNight/owls" to "1",
            "beat/Side" to "",
            "conversation" to "Greeting",
            "conversation/speaker" to "Marta",
            "conversation/line" to "Bread?",
            "conversation/choice/0" to "Yes",
            "conversation/choice/1" to "No",
            "added/later" to "?",
        )
        assertEquals(
            StoryReading(
                storylines = listOf(
                    StoryReading.Storyline("Village", beat = "GetBread", facts = listOf(StoryReading.Fact("loaves", "2"), StoryReading.Fact("hasKey", "false"))),
                    StoryReading.Storyline("VillageAtNight", isOver = true, facts = listOf(StoryReading.Fact("owls", "1"))),
                    StoryReading.Storyline("Side"),
                ),
                conversation = StoryReading.Conversation("Greeting", speaker = "Marta", line = "Bread?", choices = listOf("Yes", "No")),
            ),
            StoryReading.of(values),
        )
    }

    @Test
    fun aGameTellingNothingOfAStoryHasNone() {
        assertNull(StoryReading.of(emptyMap()))
        assertNull(StoryReading.of(mapOf("added/later" to "?")))
        assertEquals(StoryReading(conversation = StoryReading.Conversation("Greeting")), StoryReading.of(mapOf("conversation" to "Greeting")))
    }
}
