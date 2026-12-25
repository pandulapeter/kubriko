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
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.Speaker
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.assertRoundTrip
import com.pandulapeter.kubrikoCreator.commands.commandContext
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

/**
 * Adds a script with who speaks in it, who weren't in the cast.
 */
class InsertWrittenCastTest {
    private val villager = ActorTypeDefinition("Villager")

    private fun farewellOf(speaker: String) = EventDefinition(EventType.CONVERSATION, name = "Farewell", blocks = listOf(ConversationBlock.Say(Speaker.Member(speaker), "Bye.")))

    private fun inputOf(actorType: String) = InsertWritten.Input(Conversations.TYPE_NAME, events = listOf(farewellOf("Marta")), cast = listOf(CastMemberDefinition("Marta", actorType)))

    @Test
    fun aNewMemberAndWhatTheySayAreOneStep() = runTest {
        val context = commandContext(villager)
        val (conversations, cast) = context.assertRoundTrip(Invocation(InsertWritten, inputOf("Villager"))) { context.model.conversations.toList() to context.model.cast.toList() }
        assertEquals(listOf(farewellOf("Marta")), conversations)
        assertEquals(listOf(CastMemberDefinition("Marta", "Villager")), cast)
    }

    @Test
    fun aTakenNameIsReplacedInWhatTheySayToo() = runTest {
        val context = commandContext(villager, ActorTypeDefinition("Marta"))
        val (conversations, cast) = context.assertRoundTrip(Invocation(InsertWritten, inputOf("Villager"))) { context.model.conversations.toList() to context.model.cast.toList() }
        assertEquals(listOf(farewellOf("Marta2")), conversations)
        assertEquals(listOf("Marta2"), cast.map { it.name })
    }

    @Test
    fun aMemberIsOfATypeThatIsThere() = runTest {
        assertNotNull(InsertWritten.validate(commandContext(villager), inputOf("Ghost")))
    }
}
