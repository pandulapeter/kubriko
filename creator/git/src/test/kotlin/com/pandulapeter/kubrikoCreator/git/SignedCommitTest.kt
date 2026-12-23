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

import com.pandulapeter.kubrikoCreator.testing.testDirectory
import org.eclipse.jgit.api.Git
import org.eclipse.jgit.lib.Constants
import org.eclipse.jgit.revwalk.RevCommit
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeNotNull
import java.io.File
import java.io.IOException
import kotlin.coroutines.cancellation.CancellationException
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Duration.Companion.milliseconds

/**
 * Commits in a repository set to sign them, through the real `git` program and a signing program standing in for GnuPG.
 */
class SignedCommitTest {
    private val root = testDirectory()
    private val signer = File(testDirectory(), "sign.sh")

    private fun repository(git: () -> SystemGit? = SystemGit::find, signing: String): JGitRepository {
        assumeFalse(System.getProperty("os.name").startsWith("Windows"))
        assumeNotNull(SystemGit.find())
        signer.writeText("#!/bin/sh\n$signing\n")
        signer.setExecutable(true)
        File(root, "README.md").writeText("Hello")
        Git.init().setDirectory(root).setInitialBranch("main").call().use { created ->
            created.repository.config.apply {
                setString("user", null, "name", "Tester")
                setString("user", null, "email", "tester@example.com")
                setString("user", null, "signingkey", "ABCDEF")
                setString("gpg", null, "format", "openpgp")
                setString("gpg", null, "program", signer.path)
                save()
            }
        }
        return JGitRepository(root, git)
    }

    private fun JGitRepository.commit(message: String, isCancelled: () -> Boolean = { false }) {
        commitAll(message)?.make(isCancelled)
    }

    private fun setToSign() = File(root, ".git/config").appendText("[commit]\n\tgpgsign = true\n")

    private fun <T> head(read: (RevCommit) -> T) = Git.open(root).use { git -> read(git.repository.parseCommit(git.repository.resolve(Constants.HEAD))) }

    private fun signatureOfHead() = head { it.rawGpgSignature }

    private fun messageOfHead() = head { it.fullMessage }

    @Test
    fun aCommitIsSignedByTheUsersOwnSigningProgram() {
        val repository = repository(signing = WORKING)
        setToSign()
        File(root, "deleted.txt").writeText("x")
        repository.commit("First")
        File(root, "deleted.txt").delete()
        File(root, "README.md").writeText("Changed")
        File(root, "new.txt").writeText("new")
        val message = "Second \"quoted\" árvíztűrő\n\n# Kept"
        repository.commit(message)
        assertContains(assertNotNull(signatureOfHead()).decodeToString(), "stand-in")
        assertEquals(emptyList(), repository.status().changes)
        assertEquals(listOf("Second \"quoted\" árvíztűrő", "First"), repository.history(10).map { it.message })
        assertEquals(message, messageOfHead())
    }

    @Test
    fun signingTurnedOnInAFileTheConfigurationIncludesForThisFolderCounts() {
        val repository = repository(signing = WORKING)
        val included = File(testDirectory(), "signing").apply { writeText("[commit]\n\tgpgsign = true\n") }
        File(root, ".git/config").appendText("[includeIf \"gitdir:${root.canonicalPath}/\"]\n\tpath = ${included.path}\n")
        repository.commit("First")
        assertNotNull(signatureOfHead())
    }

    @Test
    fun withoutSigningTheGitProgramMakesNoCommit() {
        val repository = repository(signing = "exit 1")
        File(root, ".git/config").appendText("[commit]\n\tgpgsign = false\n")
        repository.commit("First")
        assertNull(signatureOfHead())
    }

    @Test
    fun aCommitKeepsItsMessageAsItIsWhetherSignedOrNot() {
        val repository = repository(signing = WORKING)
        val message = "Second  \n\n\n# Kept\n"
        repository.commit(message)
        assertNull(signatureOfHead())
        assertEquals(message, messageOfHead())
        setToSign()
        repository.commit(message)
        assertNotNull(signatureOfHead())
        assertEquals(message, messageOfHead())
    }

    @Test
    fun aRepositoryGitRefusesToReadIsntCommittedUnsigned() {
        val refusing = File(testDirectory(), "git").apply {
            writeText("#!/bin/sh\nGIT_TEST_ASSUME_DIFFERENT_OWNER=1 '${assertNotNull(SystemGit.find()).program.path}' \"$@\"\n")
            setExecutable(true)
        }
        val repository = repository(git = { SystemGit(refusing) }, signing = WORKING)
        assertContains(assertFailsWith<IOException> { repository.commit("First") }.message.orEmpty(), "dubious ownership")
        assertEquals(emptyList(), repository.history(10))
    }

    @Test
    fun whatGitWarnsAboutIsntTakenForItsAnswer() {
        val warning = File(testDirectory(), "git").apply {
            writeText("#!/bin/sh\necho 'warning: something' >&2\n'${assertNotNull(SystemGit.find()).program.path}' \"$@\"\nexit=$?\necho 'warning: more' >&2\nexit \$exit\n")
            setExecutable(true)
        }
        val repository = repository(git = { SystemGit(warning) }, signing = WORKING)
        setToSign()
        repository.commit("First")
        assertNotNull(signatureOfHead())
    }

    @Test
    fun aGitThatCannotBeStartedLeavesTheAnswerToTheRepositorysConfiguration() {
        val repository = repository(git = { SystemGit(File(root, "missing-git")) }, signing = WORKING)
        repository.commit("First")
        assertNull(signatureOfHead())
        setToSign()
        assertFailsWith<IOException> { repository.commit("Second") }
        assertEquals(listOf("First"), repository.history(10).map { it.message })
    }

    @Test
    fun nothingAsksOnTheTerminal() {
        val environment = mutableMapOf("GPG_TTY" to "/dev/ttys001", "SSH_ASKPASS_REQUIRE" to "never", "GIT_DIR" to "/elsewhere")
        SystemGit.prepareEnvironment(environment)
        assertEquals(mapOf("GIT_TERMINAL_PROMPT" to "0", "SSH_ASKPASS_REQUIRE" to "force"), environment - "PATH")
    }

    @Test
    fun aCommitThatCannotBeSignedIsntMadeAndSaysWhy() {
        val repository = repository(signing = "echo 'No secret key.' >&2\nexit 2")
        setToSign()
        assertContains(assertFailsWith<IOException> { repository.commit("First") }.message.orEmpty(), "No secret key.")
        assertEquals(emptyList(), repository.history(10))
    }

    @Test
    fun withoutTheGitProgramNothingIsCommittedUnsigned() {
        val repository = repository(git = { null }, signing = WORKING)
        setToSign()
        assertContains(assertFailsWith<IOException> { repository.commit("First") }.message.orEmpty(), "git program")
        assertEquals(emptyList(), repository.history(10))
    }

    @Test
    fun whatIsSignedIsWhatWasStagedWhateverChangedSince() {
        val repository = repository(signing = WORKING)
        setToSign()
        val signing = assertNotNull(repository.commitAll("First"))
        assertEquals(emptyList(), repository.history(10))
        File(root, "README.md").writeText("Changed since")
        signing.make { false }
        assertEquals(listOf(FileChange("README.md", ChangeKind.MODIFIED)), repository.status().changes)
    }

    @Test
    fun waitingForTheKeyEndsWhenItIsCancelledOrTakesTooLong() {
        val repository = repository(signing = "sleep 30")
        setToSign()
        assertFailsWith<CancellationException> { repository.commit("First") { true } }
        val program = assertNotNull(SystemGit.find()).program
        assertContains(assertFailsWith<IOException> { JGitRepository(root) { SystemGit(program, commitTimeout = 300.milliseconds) }.commit("First") }.message.orEmpty(), "300ms")
        assertEquals(emptyList(), repository.history(10))
        assertFalse(File(root, ".git/index.lock").exists())
    }

    private companion object {
        const val WORKING = "cat > /dev/null\necho '[GNUPG:] SIG_CREATED ' >&2\necho '-----BEGIN PGP SIGNATURE-----'\necho\necho 'stand-in'\necho '-----END PGP SIGNATURE-----'"
    }
}
