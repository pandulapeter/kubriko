/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import kotlin.test.Test
import kotlin.test.assertContains

class StorylineStartCodeTest {

    @Test
    fun aFactCalledBeatIsSetRatherThanWhichBeatToStartAt() {
        val story = ManagerTypeDefinition(
            "Story",
            properties = listOf(PropertyDefinition.Number("beat")),
            events = listOf(
                EventDefinition(EventType.BEAT, name = "Opening"),
                EventDefinition(EventType.BEAT, name = "Closing", startingFacts = listOf(PropertyDefinition.Number("beat", 3f))),
            ),
        )
        assertContains(
            ManagerTypeCodeGenerator.generateManagerType(story, "com.example.game"),
            """
            |    private fun _startAt(_beat: String) {
            |        when (_beat) {
            |            "Opening" -> {
            |                storyline._startAt(Beats.Opening)
            |            }
            |            "Closing" -> {
            |                beat = 3f
            |                storyline._startAt(Beats.Closing)
            |            }
            |        }
            |    }
            |
            """.trimMargin(),
        )
    }

    @Test
    fun everyFactIsSetWhereTheGamesStartMayHaveChangedIt() {
        val story = ManagerTypeDefinition(
            "Story",
            properties = listOf(PropertyDefinition.Number("ore")),
            events = listOf(EventDefinition(EventType.BEAT, name = "Opening"), EventDefinition(EventType.GAME_STARTED, blocks = listOf(BlockDefinition.SetNumber("ore", NumberValue.Fixed(10f))))),
        )
        assertContains(ManagerTypeCodeGenerator.generateManagerType(story, "com.example.game"), "            \"Opening\" -> {\n                ore = 0f\n                storyline._startAt(Beats.Opening)\n")
    }
}
