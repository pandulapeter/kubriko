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

import com.pandulapeter.kubrikoCreator.commands.AiStepOrigin
import com.pandulapeter.kubrikoCreator.commands.ChangeLog
import com.pandulapeter.kubrikoCreator.commands.ChangeRecord
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChangesSummaryTest {

    @Test
    fun othersChangesAreSummedUpButTheConversationsOwnAreNot() = runTest {
        val log = ChangeLog()
        log.record("add_block", CommandTarget.BlockType("Ball", 2, 1))
        log.record("add_block", CommandTarget.BlockType("Ball", 2, 2), origin = AiStepOrigin("mine"), isByAi = true)
        log.record("rename_scene", CommandTarget.Scene("level"), step = ChangeRecord.Step.UNDO)
        log.record("add_block", null, isByAi = true)
        assertEquals(
            "Changed in the editor since your last turn, by the user unless marked, oldest first: add_block at Ball#2.1; undid rename_scene at " +
                "Scene level; (another AI client) add_block. Read their files again before you change them.",
            ChangesSummary.of(log, since = 0, conversationId = "mine"),
        )
        assertNull(ChangesSummary.of(log, since = 4, conversationId = "mine"))
    }

    @Test
    fun aConversationsOwnChangeAloneIsNoNews() = runTest {
        val log = ChangeLog()
        log.record("add_block", null)
        log.record("add_block", null, origin = AiStepOrigin("mine"), isByAi = true)
        assertNull(ChangesSummary.of(log, since = 1, conversationId = "mine"))
    }

    @Test
    fun typingIntoOneFieldPushesNoEarlierChangeOut() = runTest {
        val log = ChangeLog(capacity = 5)
        log.record("delete_actor_type", CommandTarget.BlockType("Bat"))
        repeat(205) { log.record("edit_property", CommandTarget.BlockType("Player")) }
        assertEquals(206, log.revision)
        assertEquals(
            "Changed in the editor since your last turn, by the user unless marked, oldest first: delete_actor_type at Bat; edit_property at " +
                "Player. Read their files again before you change them.",
            ChangesSummary.of(log, since = 0, conversationId = "mine"),
        )
        assertEquals(listOf("edit_property"), log.since(100).map { it.commandName }, "The typing went on after the 100th change.")
    }

    @Test
    fun changesNoLongerKeptAreCounted() = runTest {
        val log = ChangeLog(capacity = 2)
        repeat(5) { index ->
            repeat(3) { log.record("add_block", CommandTarget.BlockType("Ball", 0, index)) }
        }
        assertEquals(15, log.revision)
        assertEquals(
            "Changed in the editor since your last turn, by the user unless marked, oldest first: 3 earlier changes; add_block at Ball#0.3; " +
                "add_block at Ball#0.4. " +
                "Read their files again before you change them.",
            ChangesSummary.of(log, since = 0, conversationId = null),
        )
        assertContains(ChangesSummary.of(log, since = 6, conversationId = null).orEmpty(), "oldest first: 1 earlier changes; add_block at Ball#0.3")
    }
}
