/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ai.assistant

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.commands.AiStepOrigin
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.UserQuestions
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.project.RememberForNextTime
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.context.ConversationStart
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertSame

class OpenProjectAccessTest {

    @Test
    fun withoutAnOpenProjectNothingIsReadOrUndone() = runTest {
        val access = OpenProjectAccess.of { null }

        assertNull(access.digest(readsClaudeFiles = true))
        assertNull(access.changeLog())
        assertNull(access.undoTurn("conversation", sinceRevision = 0))
        assertNull(access.takeSummary("conversation"))
    }

    @Test
    fun theOpenProjectIsReadThroughItsCommands() = runTest {
        val executor = CommandExecutor(commandContext(ActorTypeDefinition("Ball")), testScope())
        val access = OpenProjectAccess.of { executor }

        assertSame(executor.changeLog, access.changeLog())
        assertEquals(ConversationStart.of(executor.context), access.digest(readsClaudeFiles = true))
    }

    @Test
    fun onlyAnAgentThatDoesntReadTheFoldersRulesIsToldOfThem() = runTest {
        val executor = CommandExecutor(commandContext(), testScope())
        val root = executor.context.project.rootDirectory
        File(root, "ui/CLAUDE.md").apply { parentFile.mkdirs() }.writeText("No shadows.")
        val access = OpenProjectAccess.of { executor }
        assertFalse("ui/CLAUDE.md" in access.digest(readsClaudeFiles = true)!!)
        assertContains(access.digest(readsClaudeFiles = false)!!, "ui/CLAUDE.md")
        val menu = File(root, "ui/Menu.kt").path
        assertEquals(listOf("ui/CLAUDE.md"), access.rulesUnreadFor(listOf(menu), known = emptyList(), readsClaudeFiles = false))
        assertEquals(emptyList(), access.rulesUnreadFor(listOf("ui/Menu.kt"), known = listOf(menu, File(root, "ui/CLAUDE.md").path), readsClaudeFiles = false))
        assertEquals(emptyList(), access.rulesUnreadFor(listOf(File(root.parentFile, "elsewhere/Menu.kt").path), known = emptyList(), readsClaudeFiles = false))
    }

    @Test
    fun aForgottenConversationLeavesNothingToAnswer() = runTest {
        val executor = CommandExecutor(commandContext(), testScope())
        val questions = executor.context.questions
        val asked = async(start = CoroutineStart.UNDISPATCHED) { questions.ask("How many lives?", listOf("Three"), AiStepOrigin("conversation")) }
        val other = async(start = CoroutineStart.UNDISPATCHED) { questions.ask("How fast?", listOf("Fast"), AiStepOrigin("other")) }
        OpenProjectAccess.of { executor }.forgetConversation("conversation")
        assertEquals(listOf("How fast?"), questions.pending.value.map { it.text })
        assertEquals(UserQuestions.LEFT_UNANSWERED, asked.await())
        other.cancel()
    }

    @Test
    fun theSummaryAConversationNotedThroughItsToolsIsTakenOnce() = runTest {
        val executor = CommandExecutor(commandContext(), testScope())
        val access = OpenProjectAccess.of { executor }
        executor.call(RememberForNextTime.name, buildJsonObject { put("summary", "Made the Ball faster.") }, AiStepOrigin("conversation"))

        assertEquals("Made the Ball faster.", access.takeSummary("conversation"))
        assertNull(access.takeSummary("conversation"))
    }
}
