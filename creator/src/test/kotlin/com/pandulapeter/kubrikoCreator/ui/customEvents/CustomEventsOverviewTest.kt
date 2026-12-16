/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.customEvents

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.ui.actorTypes.AddableEvent
import com.pandulapeter.kubrikoCreator.ui.actorTypes.addableEventsOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class CustomEventsOverviewTest {

    @Test
    fun aNewNameIsFreeIgnoringCase() {
        assertEquals("NewEvent", freeCustomEventName(listOf("Hit")))
        assertEquals("NewEvent3", freeCustomEventName(listOf("newevent", "NewEvent2")))
    }

    @Test
    fun theShownOneIsTheSelectedWhileItExistsOtherwiseTheFirstByName() {
        val events = listOf(CustomEventDefinition("Zap"), CustomEventDefinition("Hit"))
        assertEquals("Zap", shownCustomEvent(events, "Zap")?.name)
        assertEquals("Hit", shownCustomEvent(events, "Gone")?.name)
        assertNull(shownCustomEvent(emptyList(), "Hit"))
    }

    @Test
    fun itsUseNamesTheSendersAndTheReceivers() {
        val types = listOf(
            ActorTypeDefinition("Enemy", events = listOf(EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Hit"))),
            ManagerTypeDefinition("Game", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.SendEvent("Hit"))))),
        )
        assertEquals(CustomEventUse(senders = listOf(types[1]), receivers = listOf(types[0])), useOf(CustomEventDefinition("Hit"), types))
    }

    @Test
    fun aTypeWhoseKotlinSendsItIsASender() {
        val game = ManagerTypeDefinition("Game", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Kotlin("scenes.sendHit()")))))
        val menu = ManagerTypeDefinition("Menu", kotlinUi = "Button(onClick = { scenes.queueHit() }) {}")
        val other = ManagerTypeDefinition("Other", kotlinUi = "Text(\"sendHit\")")
        assertEquals(listOf(game, menu), useOf(CustomEventDefinition("Hit"), listOf(game, menu, other)).senders)
    }

    @Test
    fun receivingACustomEventIsOneEntryPerCustomEventOrOneToChooseLater() {
        val types = listOf(EventType.EVERY_FRAME, EventType.CUSTOM_EVENT)
        assertEquals(
            listOf(AddableEvent(EventType.EVERY_FRAME), AddableEvent(EventType.CUSTOM_EVENT, "Hit"), AddableEvent(EventType.CUSTOM_EVENT, "Zap")),
            addableEventsOf(types, listOf("Zap", "Hit")),
        )
        assertEquals(listOf(AddableEvent(EventType.EVERY_FRAME), AddableEvent(EventType.CUSTOM_EVENT)), addableEventsOf(types, emptyList()))
    }
}
