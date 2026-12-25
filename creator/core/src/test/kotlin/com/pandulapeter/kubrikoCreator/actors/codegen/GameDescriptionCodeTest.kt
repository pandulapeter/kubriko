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

import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class GameDescriptionCodeTest {
    private val village = ManagerTypeDefinition(
        "Village",
        properties = listOf(PropertyDefinition.Number("loaves"), PropertyDefinition.Toggle("hasKey"), PropertyDefinition.Text("title"), PropertyDefinition.NumberList("prices"), PropertyDefinition.Color("sky")),
        events = listOf(EventDefinition(EventType.BEAT, name = "GetBread")),
    )

    private fun wiring(vararg types: ManagerTypeDefinition, hasConversations: Boolean = false) =
        ManagerTypeCodeGenerator.generateWiring(types.map { it.name }, "com.example.game", hasConversations = hasConversations, storylines = types.toList())

    @Test
    fun theBeatAndTheFactsOfEachStorylineAreTold() {
        val code = wiring(ManagerTypeDefinition("Hud", properties = listOf(PropertyDefinition.Number("score"))), village)
        assertContains(
            code,
            """
            |    fun describeGame(kubriko: Kubriko): Map<String, String>? = buildMap {
            |        kubriko.get<Village>().let { story ->
            |            put("beat/Village", story._beatName)
            |            put("fact/Village/loaves", story.loaves.asText())
            |            put("fact/Village/hasKey", story.hasKey.toString())
            |            put("fact/Village/title", story.title)
            |            put("fact/Village/prices", story.prices.joinToString { it.asText() })
            |        }
            |    }
            |
            """.trimMargin(),
        )
        assertContains(code, "import com.pandulapeter.kubriko.helpers.extensions.get\n")
        assertContains(code, "private fun Float.asText()")
        assertFalse("Hud/" in code, "A Manager type without beats is no storyline.")
        assertFalse("conversations" in code)
    }

    @Test
    fun aGameWithoutAStoryTellsNothing() {
        val code = wiring(ManagerTypeDefinition("Hud"))
        assertContains(code, "    fun describeGame(kubriko: Kubriko): Map<String, String>? = null\n")
        assertFalse("helpers.extensions.get" in code)
        assertTrue(GameDescriptionCode.isProvidedBy(code))
        assertTrue(GameDescriptionCode.isProvidedBy("$code// Mine."))
        assertFalse(GameDescriptionCode.isProvidedBy("object KubrikoWiring"))
    }

    @Test
    fun whatIsBeingSaidIsTold() {
        val code = wiring(hasConversations = true)
        assertContains(code, "        val conversations = GeneratedConversations.of(kubriko)\n")
        assertContains(code, "                put(\"conversation/line\", line.text)\n")
    }
}
