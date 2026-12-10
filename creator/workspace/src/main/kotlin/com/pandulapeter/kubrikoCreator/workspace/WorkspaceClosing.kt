/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import com.pandulapeter.kubrikoCreator.actors.store.BlockTypesController
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Closes a workspace in the order its parts depend on: the changes already requested are made (and no new one is
 * accepted), so that what they change in the types is in memory before it is written; then the game stops; then the
 * pending writes land, this computer's choices ([localChoices], each flushing one) first; and only then is [scope],
 * which every change and write runs in, cancelled, and the Gradle connection closed. The project's lock goes last, so
 * the next opening of the project, which waits for this one to close, finds it free. Each wait is bounded, so a hung
 * game, change, or write can't keep the workspace open.
 */
internal suspend fun closeWorkspace(
    commands: CommandExecutor,
    sessions: SessionController,
    blockTypes: BlockTypesController?,
    localChoices: List<suspend () -> Unit>,
    scope: CoroutineScope,
    processes: ProjectProcesses,
    ioDispatcher: CoroutineDispatcher,
) {
    withTimeoutOrNull(CLOSE_COMMANDS_TIMEOUT_IN_MILLISECONDS) { commands.closeAndAwaitIdle() }
    withTimeoutOrNull(CLOSE_GAME_TIMEOUT_IN_MILLISECONDS) { sessions.closeAndJoin() }
    withTimeoutOrNull(CLOSE_WRITE_TIMEOUT_IN_MILLISECONDS) {
        localChoices.forEach { flush -> flush() }
        blockTypes?.awaitWritten()
    }
    scope.cancel()
    withContext(ioDispatcher) {
        try {
            processes.build.close()
        } finally {
            processes.projectLock.close()
        }
    }
}
