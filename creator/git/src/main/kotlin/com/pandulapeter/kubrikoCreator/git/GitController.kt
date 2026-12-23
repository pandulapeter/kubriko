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
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.eclipse.jgit.api.errors.GitAPIException
import org.eclipse.jgit.api.errors.JGitInternalException
import java.io.IOException

/**
 * The project's version control: what changed since the last commit, committing it, the history, and discarding
 * changes. Operations run one at a time, off the main thread; refreshes are coalesced, so that at most one runs and one
 * waits however many are requested.
 *
 * @param openRepository The project's repository, or null if it has none.
 * @param createRepository Makes the project a repository, committing everything with the given message
 *   ([GitRepository.commitAll] says when it is given up).
 * @param generatedPath Where the project's generated code lives, for grouping it with its Actor types.
 */
public class GitController(
    private val openRepository: () -> GitRepository?,
    private val createRepository: (message: String, isCancelled: () -> Boolean) -> GitRepository,
    private val generatedPath: String?,
    private val scope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val report: (ConsoleEntry) -> Unit,
    private val firstCommitMessage: String = "Start version control with Kubriko Creator.",
) {
    private val _state = MutableStateFlow<GitState>(GitState.Loading)
    /**
     * What the version control panel shows, updated after every operation.
     */
    public val state: StateFlow<GitState> = _state.asStateFlow()
    private val operations = Mutex()
    private val refreshes = Channel<Unit>(Channel.CONFLATED)

    init {
        scope.launch {
            for (request in refreshes) {
                try {
                    val result = perform { repository, _ -> (repository?.let { readState(it) } ?: GitState.NoRepository) to GitResult.Done }
                    if (result is GitResult.Failed) report(ConsoleEntry.Status(GitStatus.FAILED, isError = true, arguments = listOf(result.reason)))
                } catch (exception: Throwable) {
                    if (exception is CancellationException) throw exception
                    currentCoroutineContext()[CoroutineExceptionHandler]?.handleException(currentCoroutineContext(), exception)
                }
            }
        }
        refresh()
    }

    /**
     * Reads the repository again, in the background.
     */
    public fun refresh() {
        refreshes.trySend(Unit)
    }

    /**
     * Commits every change, if the repository's status says there are any and none is in conflict. The status is read
     * after the files were written, inside the operation, since [state] may not have caught up with them yet.
     *
     * @return What happened. Only a commit is reported; the caller reports the rest.
     */
    @EditorMutation
    public suspend fun commit(message: String): GitResult {
        val result = change { repository, isCancelled ->
            if (repository == null) return@change GitState.NoRepository to GitResult.NoRepository
            val status = repository.status()
            when {
                status.changes.isEmpty() -> readState(repository, status) to GitResult.NothingToCommit
                status.changes.any { it.kind == ChangeKind.CONFLICTING } -> readState(repository, status) to GitResult.Conflicts
                else -> {
                    repository.commitAll(message.trim(), isCancelled)
                    readState(repository) to GitResult.Done
                }
            }
        }
        if (result == GitResult.Done) report(ConsoleEntry.Status(GitStatus.COMMITTED))
        return result
    }

    /**
     * Restores [paths] to how the last commit has them.
     */
    @EditorMutation
    public suspend fun discard(paths: Collection<String>): GitResult = change { repository, _ ->
        if (repository == null) return@change GitState.NoRepository to GitResult.NoRepository
        repository.discard(paths)
        readState(repository) to GitResult.Done
    }

    /**
     * Makes the project a repository with everything in it committed. Only success is reported, as by [commit].
     */
    @EditorMutation
    public suspend fun startVersionControl(): GitResult {
        val result = change { _, isCancelled -> readState(createRepository(firstCommitMessage, isCancelled)) to GitResult.Done }
        if (result == GitResult.Done) report(ConsoleEntry.Status(GitStatus.REPOSITORY_CREATED))
        return result
    }

    /**
     * Runs [operation] as [perform] does, reading the repository again when it failed or was cancelled, since a part of it
     * may have been made.
     */
    private suspend fun change(operation: (repository: GitRepository?, isCancelled: () -> Boolean) -> Pair<GitState, GitResult>): GitResult {
        var isFinished = false
        try {
            return perform(operation).also { isFinished = it !is GitResult.Failed }
        } finally {
            if (!isFinished) refresh()
        }
    }

    private fun readState(repository: GitRepository, status: RepositoryStatus = repository.status()) = GitState.Ready(
        branch = status.branch,
        changes = ChangeGrouping.group(status.changes, generatedPath),
        history = repository.history(HISTORY_SIZE),
    )

    /**
     * Runs [operation] on the repository, one at a time and off the main thread, and takes the state it returns.
     *
     * @return What [operation] returned besides the state, or why git failed.
     */
    private suspend fun perform(operation: (repository: GitRepository?, isCancelled: () -> Boolean) -> Pair<GitState, GitResult>): GitResult {
        val (state, result) = operations.withLock {
            withContext(ioDispatcher) {
                try {
                    operation(openRepository()) { !isActive }
                } catch (exception: GitAPIException) {
                    null to GitResult.Failed(reasonOf(exception))
                } catch (exception: JGitInternalException) {
                    null to GitResult.Failed(reasonOf(exception))
                } catch (exception: IOException) {
                    null to GitResult.Failed(reasonOf(exception))
                }
            }
        }
        state?.let { _state.value = it }
        return result
    }

    /**
     * What went wrong in words: JGit wraps the reason (a locked index, a full disk) in exceptions that only name the operation.
     */
    private fun reasonOf(exception: Exception): String {
        val cause = generateSequence<Throwable>(exception) { it.cause }.last()
        return (cause.message ?: exception.message)?.trim()?.ifEmpty { null } ?: cause.toString()
    }

    private companion object {
        const val HISTORY_SIZE = 50
    }
}
