/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.git

import com.pandulapeter.kubrikoCreator.foundation.findProgram
import com.pandulapeter.kubrikoCreator.foundation.pathFolders
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource

/**
 * The `git` [program] of this computer, for signing commits: JGit doesn't run the user's own signing setup (GPG, SSH, or a
 * program such as a password manager's), and doesn't read every place that turns signing on.
 */
internal class SystemGit(
    val program: File,
    private val commitTimeout: Duration = 10.minutes,
) {
    /**
     * Whether commits in the repository at [directory] are signed, by all of the user's git configuration, conditional
     * includes among it; null when git can't tell.
     */
    fun isSigning(directory: File): Boolean? {
        val result = run(directory, listOf("config", "--bool", "--get", "commit.gpgsign"), timeout = 10.seconds)
        return when (result.exitCode) {
            0 -> result.output.trim().lines().last() == "true"
            NOT_SET -> false
            else -> null
        }
    }

    /**
     * Commits what the index of the repository at [directory] holds, as the user's git configuration says. The user may have
     * to unlock the signing key, and the repository's hooks run, so it waits for them, though not forever.
     *
     * @throws IOException With git's own words when it doesn't commit.
     * @throws CancellationException Once [isCancelled].
     */
    fun commit(directory: File, message: String, isCancelled: () -> Boolean) {
        val result = run(directory, listOf("commit", "--quiet", "--allow-empty", "--file=-"), input = message, timeout = commitTimeout, isCancelled = isCancelled)
        if (result.exitCode != 0) throw IOException(result.output.trim().takeLast(MAXIMUM_REASON_LENGTH).ifEmpty { "git ended with exit code ${result.exitCode}." })
    }

    private fun run(directory: File, arguments: List<String>, input: String = "", timeout: Duration, isCancelled: () -> Boolean = { false }): Result {
        val inputFile = File.createTempFile("creator-git", ".in")
        val outputFile = File.createTempFile("creator-git", ".out")
        try {
            inputFile.writeText(input)
            val process = ProcessBuilder(listOf(program.path) + arguments)
                .directory(directory)
                .redirectErrorStream(true)
                .redirectInput(inputFile)
                .redirectOutput(outputFile)
                .also { prepareEnvironment(it.environment()) }
                .start()
            try {
                val deadline = TimeSource.Monotonic.markNow() + timeout
                while (!process.waitFor(POLL_INTERVAL.inWholeMilliseconds, TimeUnit.MILLISECONDS)) {
                    if (isCancelled()) throw CancellationException("The git program was stopped.")
                    if (deadline.hasPassedNow()) throw IOException("git didn't finish within $timeout. It may have been waiting for the signing key to be unlocked.")
                }
            } finally {
                if (process.isAlive) stop(process)
            }
            return Result(process.exitValue(), outputFile.readText())
        } finally {
            inputFile.delete()
            outputFile.delete()
        }
    }

    /**
     * Ends [process] and what it started, giving git a moment to remove its lock of the index.
     */
    private fun stop(process: Process) {
        val children = process.descendants().toList()
        process.destroy()
        children.forEach { it.destroy() }
        val hasEnded = try {
            process.waitFor(STOP_TIMEOUT.inWholeMilliseconds, TimeUnit.MILLISECONDS)
        } catch (_: InterruptedException) {
            Thread.currentThread().interrupt()
            false
        }
        if (!hasEnded) process.destroyForcibly()
        children.forEach { it.destroyForcibly() }
    }

    private class Result(val exitCode: Int, val output: String)

    companion object {
        private const val NOT_SET = 1
        private const val MAXIMUM_REASON_LENGTH = 2_000
        private val POLL_INTERVAL = 50.milliseconds
        private val STOP_TIMEOUT = 2.seconds

        /**
         * What would point git to another repository than the project's, set when Kubriko Creator is started from a git hook.
         */
        private val repositoryVariables = listOf("GIT_DIR", "GIT_WORK_TREE", "GIT_INDEX_FILE", "GIT_COMMON_DIR", "GIT_OBJECT_DIRECTORY", "GIT_ALTERNATE_OBJECT_DIRECTORIES", "GIT_NAMESPACE", "GIT_PREFIX")

        /**
         * Where git and signing programs are installed besides the folders on the `PATH`, which is short for an app started
         * from macOS' Finder or Dock.
         */
        private val unixFolders = listOf("/opt/homebrew/bin", "/usr/local/bin", "/opt/local/bin", "/usr/local/MacGPG2/bin")

        private val isWindows = System.getProperty("os.name").startsWith("Windows")
        private val isMacOs = System.getProperty("os.name").startsWith("Mac")

        /**
         * The `git` program, or null if there is none.
         */
        fun find(): SystemGit? {
            val program = if (isWindows) {
                findProgram("git.exe", pathFolders() + listOfNotNull(System.getenv("ProgramFiles")).map { File(it, "Git/cmd") })
            } else {
                val folders = pathFolders() + unixFolders.map(::File)
                val first = findProgram("git", folders)
                if (first == MACOS_STUB && isMacOs && !hasDeveloperTools()) findProgram("git", folders - MACOS_STUB.parentFile) else first
            }
            return program?.let { SystemGit(it) }
        }

        /**
         * Until Apple's developer tools are installed, this program only opens a window offering to install them.
         */
        private val MACOS_STUB = File("/usr/bin/git")

        private fun hasDeveloperTools() = try {
            val process = ProcessBuilder("/usr/bin/xcode-select", "-p").redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD).start()
            process.waitFor(5, TimeUnit.SECONDS) && process.exitValue() == 0
        } catch (_: IOException) {
            false
        }

        private fun prepareEnvironment(environment: MutableMap<String, String>) {
            repositoryVariables.forEach(environment::remove)
            environment["GIT_TERMINAL_PROMPT"] = "0"
            if (!isWindows) environment["PATH"] = (listOfNotNull(environment["PATH"]) + unixFolders).joinToString(File.pathSeparator)
        }
    }
}
