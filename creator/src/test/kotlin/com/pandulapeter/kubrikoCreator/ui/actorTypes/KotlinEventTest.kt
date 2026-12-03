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

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(ExperimentalTestApi::class)
class KotlinEventTest {

    @Test
    fun anEventOfAHandWrittenParentReadsAsItsSentence() = uiTest(width = 320, height = 320) {
        fun event(name: String, sentence: String) =
            KotlinWord("game.Walker.$name", receiver = null, path = "Words.kt", parameters = emptyList(), sentence = sentence, owner = "game.Walker", parents = setOf("game.Walker"), isEvent = true)
        val dog = ActorTypeDefinition("Dog", parent = "game.Walker", events = listOf(EventDefinition(EventType.CUSTOM_EVENT, customEvent = "game.Walker.onHit")))
        val scope = BlockScope.of(dog, listOf(dog), words = listOf(event("onHit", "When {attacker} strikes it"), event("onFed", "When it is fed")))
        val added = mutableListOf<String?>()
        showing {
            EventList(
                addableEvents = addableEventsOf(listOf(EventType.CUSTOM_EVENT), emptyList(), scope.kotlinEvents),
                events = dog.events,
                scope = scope,
                keys = listOf(1L),
                isRecentlyAdded = { false },
                selectedIndex = 0,
                onSelected = {},
                onAdded = { added += it.customEvent },
                onMoved = null,
                onRemoved = {},
            )
        }
        onNodeWithText("When attacker strikes it").assertExists()
        onNodeWithContentDescription("Add Event").performClick()
        saveSnapshot("kotlin-event-list")
        onNodeWithText("When it is fed").performClick()
        assertEquals(listOf<String?>("game.Walker.onFed"), added)
    }
}
