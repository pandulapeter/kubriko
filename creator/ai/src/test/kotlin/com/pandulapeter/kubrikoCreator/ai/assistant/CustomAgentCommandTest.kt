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

import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CustomAgentCommandTest {
    private val folder = File(File.listRoots().first(), "opt/homebrew/bin")
    private val locate = { program: String -> File(folder, program).path.takeIf { program == "opencode" } }

    @Test
    fun aProgramWithoutAFolderIsFoundAsTheShellWouldAndItsFolderGoesOnThePath() {
        val command = CustomAgentCommand.of("OPENCODE_MODEL=ollama/qwen opencode acp --port 0", "/Users/me", locate)!!
        assertEquals(File(folder, "opencode").path, command.program)
        assertEquals(listOf("acp", "--port", "0"), command.arguments)
        assertEquals("ollama/qwen", command.environment["OPENCODE_MODEL"])
        assertTrue(command.environment.getValue("PATH").startsWith("${folder.path}${File.pathSeparator}"))
    }

    @Test
    fun aPathSetOnTheCommandLineOrByTheUsersVariablesKeepsTheProgramsFolderFirst() {
        val typed = CustomAgentCommand.of("PATH=/typed/bin opencode acp", "/Users/me", locate)!!
        assertEquals("${folder.path}${File.pathSeparator}/typed/bin", typed.environment["PATH"])
        val set = CustomAgentCommand.of("PATH=/typed/bin opencode acp", "/Users/me", locate, mapOf("PATH" to "/set/bin", "MODE" to "chat"))!!
        assertEquals("${folder.path}${File.pathSeparator}/set/bin", set.environment["PATH"])
        assertEquals("chat", set.environment["MODE"])
    }

    @Test
    fun aProgramWithAFolderIsUsedAsTypedWithHomeExpandedAndWordsUnquoted() {
        val command = CustomAgentCommand.of("env MODE='chat' ~/agents/goose \"acp\"", "/Users/me", locate)!!
        assertEquals("/Users/me/agents/goose", command.program)
        assertEquals(listOf("acp"), command.arguments)
        assertEquals("chat", command.environment["MODE"])
    }

    @Test
    fun aProgramTheShellDoesntKnowIsLeftForTheSystemToFind() =
        assertEquals("goose", CustomAgentCommand.of("goose acp", "/Users/me", locate)!!.program)

    @Test
    fun aCommandLineOfVariablesAloneStartsNothing() {
        assertNull(CustomAgentCommand.of("MODE=chat", "/Users/me", locate))
        assertNull(CustomAgentCommand.of("  ", "/Users/me", locate))
    }

    @Test
    fun theCustomAgentIsNamedAfterItsProgram() = assertEquals("goose", AgentChoice.Custom("MODE=chat ~/bin/goose acp").name)
}
