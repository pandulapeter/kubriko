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
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CustomEventGraphTest {
    private val shout = EventDefinition(EventType.CUSTOM_BLOCK, name = "shout", blocks = listOf(BlockDefinition.SendEvent("Pong")))
    private val relay = EventDefinition(EventType.CUSTOM_BLOCK, name = "relay", blocks = listOf(BlockDefinition.CallBlock("shout")))
    private val echo = ActorTypeDefinition(
        name = "Echo",
        events = listOf(
            shout,
            relay,
            EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Ping", blocks = listOf(BlockDefinition.CallBlock("relay"))),
            EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Pong", blocks = listOf(BlockDefinition.SendEvent("Done"))),
            EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.SendEvent("Ping"))),
        ),
    )
    private val graph = CustomEventGraph(listOf(echo), CustomBlockCalls(listOf(echo)))

    @Test
    fun aCustomEventLeadsToWhatItsReceiversSendThroughCustomBlocksAndOnwards() {
        assertEquals(setOf("Pong"), graph.sendsOf("Echo", listOf(BlockDefinition.CallBlock("relay"))))
        assertEquals(setOf("Pong"), graph.sendsOf(CustomBlockCalls.Key("Echo", "relay")))
        assertTrue(graph.leadsTo("Ping", "Pong"))
        assertTrue(graph.leadsTo("Ping", "Done"))
        assertFalse(graph.leadsTo("Pong", "Ping"))
        assertFalse(graph.leadsTo("Done", "Ping"))
    }

    @Test
    fun theReceiversOfWhatRunsACustomBlockAreKnownSoACallInItIsCheckedToo() {
        assertEquals(setOf("Ping"), graph.receivedRunning(CustomBlockCalls.Key("Echo", "shout")))
        assertEquals(emptySet(), graph.receivedRunning(CustomBlockCalls.Key("Echo", "nothing")))
    }

    @Test
    fun sendingWhatIsRunningOrWhatLeadsBackToItLoops() {
        assertTrue(graph.wouldLoop(running = listOf("Pong"), sent = listOf("Pong")))
        assertTrue(graph.wouldLoop(running = listOf("Pong"), sent = listOf("Ping")))
        assertFalse(graph.wouldLoop(running = listOf("Ping"), sent = listOf("Done")))
        assertFalse(graph.wouldLoop(running = emptyList(), sent = listOf("Ping")))
    }

    @Test
    fun aLoopOnlyAFileEditedByHandCanMakeIsFoundAndTheAddedEventsSendIsNone() {
        assertNull(graph.firstLoop(), "The added Event's Send of Ping runs in no Event receiving one, so it is no loop.")
        val looping = echo.withEvents(echo.events + EventDefinition(EventType.CUSTOM_EVENT, customEvent = "Done", blocks = listOf(BlockDefinition.SendEvent("Ping"))))
        assertEquals("Done", CustomEventGraph(listOf(looping), CustomBlockCalls(listOf(looping))).firstLoop())
    }
}
