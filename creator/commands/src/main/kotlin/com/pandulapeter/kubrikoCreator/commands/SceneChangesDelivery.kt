/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.foundation.reportProblem
import com.pandulapeter.kubrikoCreator.scenes.SceneChange
import com.pandulapeter.kubrikoCreator.scenes.SceneStore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

/**
 * Hands what each change of a [CommandExecutor] made in the Scene files, as [scenes] recorded it, to [onSceneChanges].
 */
internal class SceneChangesDelivery(
    private val scenes: SceneStore,
    private val scope: CoroutineScope,
    private val onSceneChanges: (List<SceneChange>) -> Unit,
) {

    /**
     * Runs [change], then hands over the Scene changes it made, even when it throws. A delivery that fails never hides
     * what the change threw, nor fails one that was made: it is added to what the change threw as suppressed, or
     * reported when the change was made or cancelled, since a cancellation's suppressed are never read. A cancelled
     * delivery is no problem, unless it timed out; after a change that was made, it stops only a caller that was cancelled.
     */
    suspend fun <T> deliveringSceneChanges(change: suspend () -> T): T {
        val result = try {
            change()
        } catch (throwable: Throwable) {
            // The coroutine's own cancellation may come back from the delivery, and can't suppress itself.
            deliverSceneChanges()?.takeIf { it !== throwable }?.let { failure ->
                when {
                    failure is CancellationException && failure !is TimeoutCancellationException -> Unit
                    throwable is CancellationException -> scope.reportProblem(failure)
                    else -> throwable.addSuppressed(failure)
                }
            }
            throw throwable
        }
        deliverSceneChanges()?.let { failure ->
            if (failure is CancellationException) currentCoroutineContext().ensureActive()
            // A cancellation the caller didn't share is no problem, unless it is a timeout.
            scope.reportProblem(failure)
        }
        return result
    }

    /**
     * Hands over the Scene changes made since the last call.
     *
     * @return What [onSceneChanges] threw, if it did.
     */
    private fun deliverSceneChanges(): Throwable? = try {
        scenes.takeChanges().takeIf { it.isNotEmpty() }?.let(onSceneChanges)
        null
    } catch (failure: Throwable) {
        failure
    }
}
