/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.gameTesting

import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.manager.ActorManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

/**
 * Waits for the Actors added and removed so far to be in the scene, and for the Managers' lists of them to follow.
 *
 * The [ActorManager] applies additions and removals on a thread of its own and publishes them afterwards, and the plugins
 * keep their lists of the Actors they serve on the main thread, so neither has happened yet when a call returns. A
 * marker Actor is added and removed after them, which the [ActorManager] applies in order. What the Actors' own callbacks
 * add or remove while that happens is queued behind the marker, so the wait goes round again until a round leaves the
 * scene as it found it. Then a task queued on the main thread runs after every update queued there before it.
 */
internal class ActorQueue(
    private val actorManager: ActorManager,
) {
    fun awaitProcessed() {
        do {
            val actorsBefore = actorManager.allActors.value
            awaitMarker()
        } while (actorManager.allActors.value !== actorsBefore)
        runBlocking(Dispatchers.Main) { }
    }

    private fun awaitMarker() {
        val marker = Marker()
        actorManager.add(marker)
        actorManager.remove(marker)
        if (!marker.isRemoved.await(TIMEOUT_IN_MILLISECONDS, TimeUnit.MILLISECONDS)) {
            throw AssertionError("The game's Actors weren't added or removed within $TIMEOUT_IN_MILLISECONDS ms.")
        }
    }

    private class Marker : Actor {
        val isRemoved = CountDownLatch(1)

        override fun onRemoved() = isRemoved.countDown()
    }

    private companion object {
        const val TIMEOUT_IN_MILLISECONDS = 5_000L
    }
}
