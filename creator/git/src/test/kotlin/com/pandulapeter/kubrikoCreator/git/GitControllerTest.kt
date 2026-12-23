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

import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.testing.FakeGitRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.eclipse.jgit.api.errors.JGitInternalException
import java.io.IOException
import kotlin.coroutines.CoroutineContext
import kotlin.coroutines.EmptyCoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class, EditorMutation::class)
class GitControllerTest {
    private val reports = mutableListOf<ConsoleEntry>()
    private val generated = "src/game/generated"

    private fun TestScope.createController(
        repository: FakeGitRepository?,
        created: FakeGitRepository = FakeGitRepository(),
        onUnexpectedProblem: CoroutineContext = EmptyCoroutineContext,
        ioDispatcher: CoroutineDispatcher = UnconfinedTestDispatcher(testScheduler),
    ): GitController {
        var current: GitRepository? = repository
        return GitController(
            openRepository = { current },
            createRepository = { created.also { current = it } },
            generatedPath = generated,
            scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler) + onUnexpectedProblem),
            ioDispatcher = ioDispatcher,
            report = { reports += it },
        )
    }

    @Test
    fun refreshesAreConflated() = runTest {
        val repository = FakeGitRepository()
        val dispatcher = StandardTestDispatcher(testScheduler)
        val controller = GitController(
            openRepository = { repository },
            createRepository = { repository },
            generatedPath = generated,
            scope = CoroutineScope(backgroundScope.coroutineContext + dispatcher),
            ioDispatcher = dispatcher,
            report = { reports += it },
        )
        repeat(10) { controller.refresh() }
        runCurrent()
        assertTrue(repository.statusCalls in 1..2, "${repository.statusCalls} status reads.")
    }

    @Test
    fun aProjectWithoutARepositorySaysSo() = runTest {
        assertEquals(GitState.NoRepository, createController(repository = null).state.value)
    }

    @Test
    fun theBranchGroupedChangesAndHistoryAreShown() = runTest {
        val repository = FakeGitRepository(
            RepositoryStatus(
                branch = "main",
                changes = listOf(FileChange(".kubriko/actors/Ball.json", ChangeKind.MODIFIED), FileChange("$generated/Ball.kt", ChangeKind.MODIFIED)),
            ),
        ).apply { commits += "First" }
        val state = assertIs<GitState.Ready>(createController(repository).state.value)
        assertEquals("main", state.branch)
        assertEquals(listOf("Ball"), state.changes.map { it.title })
        assertEquals(listOf("First"), state.history.map { it.message })
    }

    @Test
    fun committingRecordsTheTrimmedMessageAndRefreshes() = runTest {
        val repository = FakeGitRepository(RepositoryStatus("main", listOf(FileChange("README.md", ChangeKind.ADDED))))
        val controller = createController(repository)
        controller.commit("  Make the Ball faster  ")
        assertEquals(listOf("Make the Ball faster"), repository.commits)
        val state = assertIs<GitState.Ready>(controller.state.value)
        assertTrue(state.changes.isEmpty())
        assertEquals(listOf("Make the Ball faster"), state.history.map { it.message })
        assertEquals(listOf<ConsoleEntry>(ConsoleEntry.Status(GitStatus.COMMITTED)), reports)
    }

    @Test
    fun discardingAnActorTypeDiscardsAllOfItsFiles() = runTest {
        val repository = FakeGitRepository(
            RepositoryStatus("main", listOf(FileChange(".kubriko/actors/Ball.json", ChangeKind.MODIFIED), FileChange("$generated/Ball.kt", ChangeKind.MODIFIED))),
        )
        val controller = createController(repository)
        assertEquals(GitResult.Done, controller.discard(assertIs<GitState.Ready>(controller.state.value).changes.single().paths))
        assertEquals(listOf<Collection<String>>(listOf(".kubriko/actors/Ball.json", "$generated/Ball.kt")), repository.discarded)
        assertTrue(assertIs<GitState.Ready>(controller.state.value).changes.isEmpty())
    }

    @Test
    fun startingVersionControlCreatesARepositoryWithAFirstCommit() = runTest {
        val created = FakeGitRepository()
        val controller = createController(repository = null, created = created)
        controller.startVersionControl()
        assertEquals(1, created.commits.size)
        assertIs<GitState.Ready>(controller.state.value)
        assertEquals(listOf<ConsoleEntry>(ConsoleEntry.Status(GitStatus.REPOSITORY_CREATED)), reports)
    }

    @Test
    fun aFailedOperationIsReportedAndKeepsTheLastState() = runTest {
        val repository = FakeGitRepository(RepositoryStatus("main", listOf(FileChange("README.md", ChangeKind.ADDED))))
        val controller = createController(repository)
        val before = controller.state.value
        repository.isFailing = true
        assertEquals(GitResult.Failed("Broken."), controller.commit("Broken"))
        assertEquals(before, controller.state.value)
    }

    @Test
    fun aLockedIndexFailsTheCommitLikeAnyOtherGitError() = runTest {
        val repository = FakeGitRepository(RepositoryStatus("main", listOf(FileChange("README.md", ChangeKind.ADDED))))
        val controller = createController(repository)
        repository.isFailing = true
        repository.failure = { JGitInternalException("Exception caught during execution of add command", IOException("Cannot lock the index.")) }
        assertEquals(GitResult.Failed("Cannot lock the index."), controller.commit("Locked"))
    }

    @Test
    fun aFirstCommitThatFailsLeavesTheRepositoryItIsInShown() = runTest {
        val created = FakeGitRepository(RepositoryStatus("main", listOf(FileChange("README.md", ChangeKind.ADDED))))
        created.signing = SigningCommit { throw IOException("No secret key.") }
        val controller = createController(repository = null, created = created)
        assertEquals(GitResult.Failed("No secret key."), assertIs<GitResult.Signing>(controller.startVersionControl()).finish())
        val state = assertIs<GitState.Ready>(controller.state.value)
        assertEquals(listOf("README.md"), state.changes.map { it.title })
        assertFalse(state.isSigning)
        assertTrue(reports.isEmpty())
    }

    @Test
    fun aCommitThatIsToBeSignedIsShownAndReportedAsSuch() = runTest {
        val repository = FakeGitRepository(RepositoryStatus("main", listOf(FileChange("README.md", ChangeKind.ADDED))))
        val controller = createController(repository)
        val seen = mutableListOf<Boolean>()
        repository.signing = SigningCommit { seen += assertIs<GitState.Ready>(controller.state.value).isSigning }
        val signing = assertIs<GitResult.Signing>(controller.commit("Signed"))
        assertTrue(repository.commits.isEmpty() && reports.isEmpty())
        assertEquals(GitResult.Done, signing.finish())
        assertEquals(listOf(true), seen)
        assertEquals(listOf("Signed"), repository.commits)
        assertEquals(GitState.Ready("main", emptyList(), repository.history(1)), controller.state.value)
        assertEquals(listOf<ConsoleEntry>(ConsoleEntry.Status(GitStatus.COMMITTED)), reports)
    }

    @Test
    fun aCommitWaitingForTheSigningProgramCanBeGivenUp() = runTest {
        val repository = FakeGitRepository(RepositoryStatus("main", listOf(FileChange("README.md", ChangeKind.ADDED))))
        repository.signing = SigningCommit { isCancelled ->
            while (!isCancelled()) Thread.sleep(5)
            throw CancellationException("The git program was stopped.")
        }
        val controller = createController(repository, ioDispatcher = Dispatchers.IO)
        val signing = async { assertIs<GitResult.Signing>(controller.commit("Signed")).finish() }
        controller.state.first { it is GitState.Ready && it.isSigning }
        controller.cancelSigning()
        assertEquals(GitResult.SigningCancelled, signing.await())
        assertFalse(assertIs<GitState.Ready>(controller.state.value).isSigning)
        val stopped = async { assertIs<GitResult.Signing>(controller.commit("Signed")).finish() }
        controller.state.first { it is GitState.Ready && it.isSigning }
        stopped.cancelAndJoin()
        assertEquals(emptyList(), repository.commits)
    }

    @Test
    fun aRepositoryThatIsGoneIsSaidToBe() = runTest {
        val controller = createController(repository = null)
        assertEquals(GitResult.NoRepository, controller.commit("Message"))
        assertEquals(GitResult.NoRepository, controller.discard(listOf("README.md")))
    }

    @Test
    fun nothingToCommitDoesntCommit() = runTest {
        val repository = FakeGitRepository()
        val controller = createController(repository)
        val statusCalls = repository.statusCalls
        assertEquals(GitResult.NothingToCommit, controller.commit("Nothing"))
        assertTrue(repository.statusCalls > statusCalls)
        assertEquals(emptyList(), repository.commits)
        assertTrue(reports.isEmpty())
    }

    @Test
    fun conflictsArentCommitted() = runTest {
        val repository = FakeGitRepository(RepositoryStatus("main", listOf(FileChange("README.md", ChangeKind.CONFLICTING))))
        val controller = createController(repository)
        assertEquals(GitResult.Conflicts, controller.commit("Merge"))
        assertEquals(emptyList(), repository.commits)
        assertTrue(reports.isEmpty())
    }

    @Test
    fun anErrorWhileRefreshingDoesNotStopLaterRefreshes() = runTest {
        val repository = FakeGitRepository()
        val problems = mutableListOf<Throwable>()
        val controller = createController(repository, onUnexpectedProblem = CoroutineExceptionHandler { _, exception -> problems += exception })
        repository.isFailing = true
        repository.failure = { StackOverflowError() }
        controller.refresh()
        repository.isFailing = false
        repository.status = repository.status.copy(branch = "other")
        controller.refresh()
        assertEquals("other", assertIs<GitState.Ready>(controller.state.value).branch)
        assertIs<StackOverflowError>(problems.single())
    }

    @Test
    fun aFailedRefreshIsReported() = runTest {
        val repository = FakeGitRepository()
        val controller = createController(repository)
        repository.isFailing = true
        repository.status = repository.status.copy(branch = "other")
        controller.refresh()
        assertEquals(listOf<ConsoleEntry>(ConsoleEntry.Status(GitStatus.FAILED, isError = true, arguments = listOf("Broken."))), reports)
    }
}
