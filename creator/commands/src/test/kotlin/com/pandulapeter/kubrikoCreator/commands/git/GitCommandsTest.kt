/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.git

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.CommandHistory
import com.pandulapeter.kubrikoCreator.commands.CommandOutcome
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.NoInput
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CreateActorType
import com.pandulapeter.kubrikoCreator.commands.blockTypesController
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.gitController
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.git.ChangeKind
import com.pandulapeter.kubrikoCreator.git.FileChange
import com.pandulapeter.kubrikoCreator.git.GitState
import com.pandulapeter.kubrikoCreator.git.GitStatus
import com.pandulapeter.kubrikoCreator.git.RepositoryStatus
import com.pandulapeter.kubrikoCreator.git.SigningCommit
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.FakeGitRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import java.io.IOException
import java.util.concurrent.CountDownLatch
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class GitCommandsTest {
    private fun changed(vararg paths: String) = FakeGitRepository(RepositoryStatus("main", paths.map { FileChange(it, ChangeKind.MODIFIED) }))

    @Test
    fun versionControlIsStartedOnlyOnceAndCantBeUndone() = runTest {
        val context = commandContext(git = gitController(repository = null))
        assertNull(StartVersionControl.validate(context, NoInput))
        assertNull(StartVersionControl.apply(context, NoInput).inverse)
        assertIs<GitState.Ready>(context.git.state.value)
        val underVersionControl = commandContext(git = gitController(changed()))
        assertEquals(Rejection(CommandProblem.ALREADY_UNDER_VERSION_CONTROL), StartVersionControl.validate(underVersionControl, NoInput))
    }

    @Test
    fun committingNeedsARepositoryAMessageAndChanges() = runTest {
        assertEquals(Rejection(CommandProblem.NO_REPOSITORY), Commit.validate(commandContext(), Commit.Input("Hello.")))
        val clean = commandContext(git = gitController(changed()))
        assertEquals(CommandOutcome.Rejected(Rejection(CommandProblem.NOTHING_TO_COMMIT)), CommandExecutor(clean, testScope()).execute(Invocation(Commit, Commit.Input("Hello."))))
        val repository = changed("README.md")
        val context = commandContext(git = gitController(repository))
        assertEquals(Rejection(CommandProblem.COMMIT_MESSAGE_EMPTY), Commit.validate(context, Commit.Input("  ")))
        assertNull(Commit.validate(context, Commit.Input("Write the README.")))
        assertNull(Commit.apply(context, Commit.Input("Write the README.")).inverse)
        assertEquals(listOf("Write the README."), repository.commits)
    }

    @Test
    fun aCommitWaitingForTheSigningProgramHoldsBackNoOtherChange() = runTest {
        val isSigned = CountDownLatch(1)
        val repository = changed("README.md").apply { signing = SigningCommit { isSigned.await() } }
        val context = commandContext(git = gitController(repository, ioDispatcher = Dispatchers.IO))
        val executor = CommandExecutor(context, testScope())
        try {
            context.git.state.first { it is GitState.Ready }
            val commit = async { executor.execute(Invocation(Commit, Commit.Input("Signed."))) }
            context.git.state.first { it is GitState.Ready && it.isSigning }
            assertIs<CommandOutcome.Success>(executor.execute(Invocation(CreateActorType, ActorTypeDefinition("Ball"))))
            val beingSigned = CommandOutcome.Rejected(Rejection(CommandProblem.COMMIT_BEING_SIGNED))
            assertEquals(beingSigned, executor.execute(Invocation(Commit, Commit.Input("Another."))))
            assertEquals(beingSigned, executor.execute(Invocation(DiscardChanges, DiscardChanges.Input(listOf("README.md")))))
            assertEquals(1, executor.changeLog.revision)
            isSigned.countDown()
            assertIs<CommandOutcome.Success>(commit.await())
            assertEquals(2, executor.changeLog.revision)
        } finally {
            isSigned.countDown()
        }
        assertEquals(listOf("Signed."), repository.commits)
        assertEquals(CreateActorType.name, executor.history.value.nextUndoCommandName)
    }

    @Test
    fun aCommitThatCannotBeSignedIsRejectedAndNotRecorded() = runTest {
        val repository = changed("README.md").apply { signing = SigningCommit { throw IOException("No secret key.") } }
        val executor = CommandExecutor(commandContext(git = gitController(repository)), testScope())
        assertEquals(CommandOutcome.Rejected(Rejection(GitStatus.FAILED, "No secret key.")), executor.execute(Invocation(Commit, Commit.Input("Signed."))))
        assertEquals(0, executor.changeLog.revision)
        assertEquals(emptyList(), repository.commits)
    }

    @Test
    fun committingIsRejectedWhileAMergeLeftConflicts() = runTest {
        val repository = FakeGitRepository(RepositoryStatus("main", listOf(FileChange("README.md", ChangeKind.CONFLICTING))))
        val context = commandContext(git = gitController(repository))
        assertEquals(CommandOutcome.Rejected(Rejection(CommandProblem.COMMIT_CONFLICTS)), CommandExecutor(context, testScope()).execute(Invocation(Commit, Commit.Input("Merge."))))
        assertEquals(emptyList(), repository.commits)
    }

    @Test
    fun aCommitRightAfterAnEditIsMade() = runTest {
        val repository = changed()
        val context = commandContext(git = gitController(repository))
        repository.status = RepositoryStatus("main", listOf(FileChange("README.md", ChangeKind.MODIFIED)))
        assertEquals(emptyList(), assertIs<GitState.Ready>(context.git.state.value).changes)
        assertIs<CommandOutcome.Success>(CommandExecutor(context, testScope()).execute(Invocation(Commit, Commit.Input("x"))))
        assertEquals(listOf("x"), repository.commits)
    }

    @Test
    fun aStaleNonEmptyStateMakesNoEmptyCommit() = runTest {
        val repository = changed("README.md")
        val context = commandContext(git = gitController(repository))
        repository.status = RepositoryStatus("main", emptyList())
        assertTrue(assertIs<GitState.Ready>(context.git.state.value).changes.isNotEmpty())
        assertEquals(CommandOutcome.Rejected(Rejection(CommandProblem.NOTHING_TO_COMMIT)), CommandExecutor(context, testScope()).execute(Invocation(Commit, Commit.Input("x"))))
        assertEquals(emptyList(), repository.commits)
    }

    @Test
    fun aFailedCommitIsRejectedWithItsReasonAndNotRecorded() = runTest {
        val repository = changed("README.md")
        val context = commandContext(git = gitController(repository))
        val rejections = mutableListOf<Rejection>()
        val executor = CommandExecutor(context, testScope(), onRejected = { rejections += it })
        repository.isFailing = true
        executor.dispatch(Invocation(Commit, Commit.Input("Write the README.")))
        assertEquals(listOf(Rejection(GitStatus.FAILED, "Broken.")), rejections)
        assertNull(executor.history.value.nextUndoCommandName)
    }

    @Test
    fun onlyChangedFilesCanBeDiscarded() = runTest {
        val repository = changed("README.md", "build.gradle.kts")
        val context = commandContext(git = gitController(repository))
        assertEquals(Rejection(CommandProblem.CHANGE_MISSING, "Game.kt"), DiscardChanges.validate(context, DiscardChanges.Input(listOf("README.md", "Game.kt"))))
        val outcome = CommandExecutor(context, testScope()).execute(Invocation(DiscardChanges, DiscardChanges.Input(listOf("README.md"))))
        assertIs<CommandOutcome.Success>(outcome)
        assertEquals(listOf<Collection<String>>(listOf("README.md")), repository.discarded)
        assertTrue(assertIs<GitState.Ready>(context.git.state.value).changes.none { it.title == "README.md" })
    }

    @Test
    fun discardingNamesAtLeastOneFile() {
        assertFailsWith<IllegalArgumentException> { DiscardChanges.Input(emptyList()) }
    }

    @Test
    fun discardingATypesFileDropsItsStepAndReadsTheTypesBackBeforeTheNextChange() = runTest {
        val repository = changed(".kubriko/actors/Wall.json")
        val types = FakeBlockTypeRepository()
        val context = commandContext(git = gitController(repository), blockTypes = blockTypesController(repository = types))
        val executor = CommandExecutor(context, testScope())
        executor.execute(Invocation(CreateActorType, ActorTypeDefinition("Wall")))
        types.stored.remove("Wall")
        assertIs<CommandOutcome.Success>(executor.execute(Invocation(DiscardChanges, DiscardChanges.Input(listOf(".kubriko/actors/Wall.json")))))
        assertEquals(CommandHistory(), executor.history.value)
        assertEquals(emptyList(), context.blockTypes!!.types.value)
    }

    @Test
    fun versionControlIsLeftAloneWhileATypeCannotBeWritten() = runTest {
        val repository = changed("README.md", ".kubriko/actors/Ball.json")
        val types = FakeBlockTypeRepository().apply { failingNames += "Ball" }
        val context = commandContext(git = gitController(repository), blockTypes = blockTypesController(repository = types))
        val executor = CommandExecutor(context, testScope())
        executor.execute(Invocation(CreateActorType, ActorTypeDefinition("Ball")))
        val notWritten = CommandOutcome.Rejected(Rejection(CommandProblem.CHANGES_NOT_WRITTEN, "Ball", "Locked."))
        assertEquals(notWritten, executor.execute(Invocation(Commit, Commit.Input("Add the Ball."))))
        assertEquals(notWritten, executor.execute(Invocation(DiscardChanges, DiscardChanges.Input(listOf("README.md")))))
        assertEquals(emptyList(), repository.commits)
        assertEquals(emptyList(), repository.discarded)
        types.failingNames.clear()
        advanceTimeBy(2_001)
        assertIs<CommandOutcome.Success>(executor.execute(Invocation(Commit, Commit.Input("Add the Ball."))))
        assertEquals(listOf("Add the Ball."), repository.commits)
    }

    @Test
    fun versionControlIsNotStartedWhileATypeCannotBeWritten() = runTest {
        val types = FakeBlockTypeRepository().apply { failingNames += "Ball" }
        val context = commandContext(git = gitController(repository = null), blockTypes = blockTypesController(repository = types))
        val executor = CommandExecutor(context, testScope())
        executor.execute(Invocation(CreateActorType, ActorTypeDefinition("Ball")))
        val outcome = executor.execute(Invocation(StartVersionControl, NoInput))
        assertEquals(CommandOutcome.Rejected(Rejection(CommandProblem.CHANGES_NOT_WRITTEN, "Ball", "Locked.")), outcome)
        assertEquals(GitState.NoRepository, context.git.state.value)
    }
}
