/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.mcp.clients

import org.junit.Assume.assumeFalse
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.io.path.createTempDirectory
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue
import kotlin.time.Duration.Companion.seconds
import kotlin.time.measureTimedValue

/**
 * Runs real processes through a real shell, so it only runs where there is one (not on Windows).
 */
class ShellProcessRunnerTest {
    private val isWindows = System.getProperty("os.name").orEmpty().lowercase().contains("windows")
    private val runner = ShellProcessRunner(shell = "/bin/sh")

    @Test
    fun argumentsArePassedAsTheyAre() {
        assumeFalse(isWindows)
        val result = runner.run("printf", listOf("%s|", "Authorization: Bearer abc", "it's \"quoted\"", "\$HOME", "a;b"))
        assertEquals(0, result.exitCode)
        assertEquals("Authorization: Bearer abc|it's \"quoted\"|\$HOME|a;b|", result.output)
    }

    @Test
    fun theCommandMaySetEnvironmentVariablesFirst() {
        assumeFalse(isWindows)
        assertEquals("personal", runner.run("PROFILE_NAME=personal sh", listOf("-c", "printf %s \"\$PROFILE_NAME\"")).output)
        assertTrue(runner.exists("PROFILE_NAME=personal sh"))
    }

    @Test
    fun aliasesFromTheShellsStartupFilesWorkLikeInATerminal() {
        assumeFalse(isWindows || !File("/bin/zsh").canExecute())
        val home = createTempDirectory().toFile()
        try {
            File(home, ".zshrc").writeText("alias claude-personal='PROFILE_NAME=personal sh'\n")
            val runner = ShellProcessRunner(shell = "/bin/zsh", environment = mapOf("ZDOTDIR" to home.absolutePath))
            assertTrue(runner.exists("claude-personal"))
            assertEquals("personal", runner.run("claude-personal", listOf("-c", "printf %s \"\$PROFILE_NAME\"")).output.lines().last())
        } finally {
            home.deleteRecursively()
        }
    }

    @Test
    fun aShadowingAliasCanBeGonePast() {
        assumeFalse(isWindows || !File("/bin/zsh").canExecute())
        val home = createTempDirectory().toFile()
        try {
            File(home, ".zshrc").writeText("alias sh='echo Use something else'\n")
            val runner = ShellProcessRunner(shell = "/bin/zsh", environment = mapOf("ZDOTDIR" to home.absolutePath))
            assertEquals("Use something else -c echo real", runner.run("sh", listOf("-c", "echo real")).output.lines().last())
            assertEquals("real", runner.run("command sh", listOf("-c", "echo real")).output.lines().last())
            assertSameFile("/bin/sh", runner.locate("command sh"))
            assertTrue(runner.exists("command sh"))
        } finally {
            home.deleteRecursively()
        }
    }

    @Test
    fun theNoticesOfShellsWithoutATerminalAreLeftOut() {
        assumeFalse(isWindows)
        val folder = createTempDirectory().toFile()
        try {
            val dashLikeShell = File(folder, "sh").apply {
                writeText("#!/bin/sh\necho \"sh: 0: can't access tty; job control turned off\" >&2\nexec /bin/sh \"\$@\"\n")
                setExecutable(true)
            }
            val runner = ShellProcessRunner(shell = dashLikeShell.absolutePath)
            assertEquals("personal", runner.run("PROFILE_NAME=personal sh", listOf("-c", "printf %s \"\$PROFILE_NAME\"")).output)
        } finally {
            folder.deleteRecursively()
        }
    }

    @Test
    fun missingProgramsAreReportedAndFailuresKeepTheirOutput() {
        assumeFalse(isWindows)
        assertFalse(runner.exists("kubriko-creator-no-such-program"))
        val result = runner.run("sh", listOf("-c", "echo broken >&2; exit 3"))
        assertEquals(3, result.exitCode)
        assertEquals("broken", result.output)
    }

    @Test
    fun programsAreLocatedByTheirFullPath() {
        assumeFalse(isWindows)
        assertSameFile("/bin/sh", runner.locate("sh"))
        assertNull(runner.locate("kubriko-creator-no-such-program"))
    }

    @Test
    fun whatAStartupFileLeavesRunningDoesntHoldUpTheAnswer() {
        assumeFalse(isWindows)
        val result = measureTimedValue { runner.run("(sleep 60 &); echo", listOf("x")) }
        assertEquals(ProcessRunner.Result(0, "x"), result.value)
        assertTrue(result.duration < 30.seconds, "It took ${result.duration}.")
    }

    @Test
    fun aShellThatNeverAnswersIsStoppedAndToldApartFromAMissingProgram() {
        assumeFalse(isWindows)
        val runner = ShellProcessRunner(shell = "/bin/sh", timeoutInSeconds = 1)
        val marker = "61.${System.nanoTime()}"
        assertFailsWith<ProcessTimeoutException> { runner.run("sh", listOf("-c", "sleep $marker; true")) }
        val left = ProcessHandle.allProcesses().filter { process -> process.info().commandLine().map { marker in it }.orElse(false) }.toList()
        left.forEach { it.onExit().get(5, TimeUnit.SECONDS) }
    }

    /**
     * Where `/bin` links to `/usr/bin` (Ubuntu), the shell finds `/usr/bin/sh` first.
     */
    private fun assertSameFile(expected: String, actual: String?) {
        assertTrue(actual != null && actual.startsWith("/"), "expected a full path, got $actual")
        assertEquals(File(expected).canonicalPath, File(actual).canonicalPath)
    }

    @Test
    fun onWindowsTheProgramWhereFindsIsOneWindowsCanRun() {
        val output = "C:\\Program Files\\nodejs\\npx\r\nC:\\Program Files\\nodejs\\npx.cmd\r\n"
        assertEquals("C:\\Program Files\\nodejs\\npx.cmd", windowsProgramOf(output))
        assertEquals("C:\\tools\\node.exe", windowsProgramOf("C:\\tools\\node.cmd\nC:\\tools\\node.exe"))
        assertNull(windowsProgramOf("C:\\tools\\npx"))
        assertNull(windowsProgramOf(""))
    }
}
