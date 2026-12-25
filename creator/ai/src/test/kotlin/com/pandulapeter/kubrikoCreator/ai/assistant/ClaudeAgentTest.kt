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

import com.pandulapeter.kubrikoCreator.commands.CommandRegistry
import com.pandulapeter.kubrikoCreator.context.FileGuide
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import java.io.File
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ClaudeAgentTest {

    @Test
    fun claudeRunsThroughNpxWithItsFolderOnThePath() {
        val npx = File("/opt/homebrew/bin/npx")
        val command = RegistryAgent.npxCommand(RegistryAgent.claude.distribution as AgentDistribution.Npx, npx, mapOf("CLAUDE_CONFIG_DIR" to "/Users/someone/.claude-personal"))
        assertEquals(npx.path, command.program)
        assertEquals(listOf("--yes", "@agentclientprotocol/claude-agent-acp@0.99.0"), command.arguments)
        assertTrue(command.environment.getValue("PATH").startsWith("${npx.parent}${File.pathSeparator}"))
        assertEquals("/Users/someone/.claude-personal", command.environment["CLAUDE_CONFIG_DIR"])
    }

    @Test
    fun aPathTheUserSetsForAnAgentKeepsItsProgramsFolderFirst() {
        val npx = File("/opt/homebrew/bin/npx")
        val distribution = RegistryAgent.claude.distribution as AgentDistribution.Npx
        assertEquals("${npx.parent}${File.pathSeparator}/users/bin", RegistryAgent.npxCommand(distribution, npx, mapOf("PATH" to "/users/bin")).environment["PATH"])
        assertEquals("${npx.parent}${File.pathSeparator}/users/bin", RegistryAgent.uvxCommand(AgentDistribution.Uvx("agent"), npx, mapOf("PATH" to "/users/bin")).environment["PATH"])
        val onWindows = RegistryAgent.withFolderOnPath(npx, mapOf("Path" to "/users/bin"), isNameCaseSensitive = false)
        assertEquals(mapOf("Path" to "${npx.parent}${File.pathSeparator}/users/bin"), onWindows)
        val elsewhere = RegistryAgent.withFolderOnPath(npx, mapOf("Path" to "/users/bin"), isNameCaseSensitive = true)
        assertEquals("/users/bin", elsewhere["Path"])
        assertTrue(elsewhere.getValue("PATH").startsWith("${npx.parent}${File.pathSeparator}"))
    }

    @Test
    fun claudesConversationsAppendTheSystemPromptAndAllowCreatorsTools() {
        val meta = ClaudeAgentOptions.sessionMeta("Be helpful.")
        assertEquals(JsonPrimitive("Be helpful."), meta.getValue("systemPrompt").jsonObject.getValue("append"))
        val options = meta.getValue("claudeCode").jsonObject.getValue("options").jsonObject
        assertEquals(Json.parseToJsonElement("""["mcp__kubriko-creator"]"""), options.getValue("allowedTools"))
    }

    @Test
    fun theSystemPromptSaysHowToWorkAndNamesOnlyToolsThereAre() {
        val prompt = AssistantSystemPrompt.text + AssistantSystemPrompt.WRITERS_ROOM + AssistantSystemPrompt.withProject("")
        assertContains(prompt, "Build behavior from Blocks")
        assertContains(prompt, FileGuide.FOLDER)
        assertContains(prompt.replace('\n', ' '), "its type has a parent or children, which refuses a Kotlin body")
        val offered = CommandRegistry.editor.tools.map { it.name }.toSet()
        val missing = CommandRegistry.editor.commands.map { it.name }.filter { '_' in it && it !in offered && it in prompt }
        assertEquals(emptyList(), missing)
        assertTrue(AssistantSystemPrompt.text.length < SYSTEM_PROMPT_BUDGET_IN_CHARACTERS, "The system prompt grew to ${AssistantSystemPrompt.text.length} characters.")
    }

    @Test
    fun theProjectsDigestComesAfterThePromptThatStaysTheSame() {
        assertEquals(AssistantSystemPrompt.text, AssistantSystemPrompt.withProject(null))
        val prompt = AssistantSystemPrompt.withProject("Project breakout.")
        assertTrue(prompt.startsWith(AssistantSystemPrompt.text))
        assertTrue(prompt.endsWith("Project breakout."))
        assertContains(prompt, "The project as it was when this conversation started")
    }

    @Test
    fun aResumedConversationIsToldThatTheDigestIsTheProjectAsItIsNow() {
        assertEquals(AssistantSystemPrompt.text, AssistantSystemPrompt.withProject(null, isResumed = true))
        val prompt = AssistantSystemPrompt.withProject("Project breakout.", isResumed = true)
        assertTrue(prompt.startsWith(AssistantSystemPrompt.text))
        assertContains(prompt, "The project as it is now, as this conversation goes on from an earlier time")
        assertTrue(prompt.endsWith("Project breakout."))
    }

    private companion object {
        /**
         * About 1,000 tokens, which the system prompt costs on every request that misses the prompt cache. How the files are
         * written belongs in the guide, which is read only when it is needed.
         */
        const val SYSTEM_PROMPT_BUDGET_IN_CHARACTERS = 4_000
    }
}
