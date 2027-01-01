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

import com.pandulapeter.kubrikoCreator.actors.store.BlockTypes
import com.pandulapeter.kubrikoCreator.actors.store.UnsavedWrites
import com.pandulapeter.kubrikoCreator.actors.store.awaitWrites
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.NoInput
import com.pandulapeter.kubrikoCreator.commands.actorTypes.FollowKotlinWords
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Has the Blocks follow the hand-written functions renamed outside Kubriko Creator ([FollowKotlinWords]), [SETTLING_TIME_IN_MILLISECONDS]
 * after the last change: a git checkout changes the Kotlin and the types one file at a time, and what it is about to write isn't written over.
 * While the files can't be read or written it tries again, waiting twice as long each time, up to [LONGEST_WAIT_IN_MILLISECONDS].
 */
internal class KotlinWordFollower(private val commands: CommandExecutor, scope: CoroutineScope) {
    private val blockTypes = commands.context.blockTypes

    init {
        blockTypes?.let { blockTypes ->
            scope.launch {
                blockTypes.model.collectLatest {
                    var wait = SETTLING_TIME_IN_MILLISECONDS
                    while (true) {
                        delay(wait)
                        if (!FollowKotlinWords.isNeeded(commands.context) || followSettled(blockTypes)) break
                        wait = (wait * 2).coerceAtMost(LONGEST_WAIT_IN_MILLISECONDS)
                    }
                }
            }
        }
    }

    /**
     * Follows at once, since a build compiles the files as they are, and returns once every change being made or
     * waiting for its turn is made and written, or writing them failed, and the generated code is as it was left; what
     * isn't on disk then.
     */
    suspend fun awaitWritesForBuild(): UnsavedWrites? {
        if (blockTypes != null && FollowKotlinWords.isNeeded(commands.context)) {
            blockTypes.awaitWrites {
                // Reading them again says so too.
            }
            if (commands.betweenChanges { blockTypes.reload() }) follow()
        }
        // No change is made while the writes are awaited, or it would be written half made with them.
        return commands.betweenChanges {
            blockTypes?.awaitWrites { return@betweenChanges it }
            blockTypes?.regenerateIfReplaced()
            blockTypes?.awaitWrites { return@betweenChanges it }
            null
        }
    }

    /**
     * Follows unless the files still change; whether they didn't.
     */
    private suspend fun followSettled(blockTypes: BlockTypes): Boolean {
        val before = blockTypes.model.value
        blockTypes.awaitWrites {
            // Reading them again says so too.
        }
        if (!blockTypes.reload() || blockTypes.model.value != before) return false
        follow()
        return true
    }

    private suspend fun follow() {
        if (!FollowKotlinWords.isNeeded(commands.context)) return
        val isDone = CompletableDeferred<Unit>()
        val rejection = commands.dispatchIfValidWatching(Invocation(FollowKotlinWords, NoInput), onSuccess = { isDone.complete(Unit) }, onFailure = { isDone.complete(Unit) })
        if (rejection == null) isDone.await()
    }

    companion object {
        const val SETTLING_TIME_IN_MILLISECONDS = 1_000L
        const val LONGEST_WAIT_IN_MILLISECONDS = 60_000L
    }
}
