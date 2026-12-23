/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.manager

import kotlinx.coroutines.ExperimentalForInheritanceCoroutinesApi
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlin.concurrent.Volatile

/**
 * A `StateFlow` of actors that tells lists apart by the instances in them. An ordinary one ignores a list that equals the one
 * before, but an actor that overrides `equals` may have been replaced by an equal one, which everyone has to follow from now on.
 */
@OptIn(ExperimentalForInheritanceCoroutinesApi::class)
internal class ActorListFlow<L : List<*>>(initialActors: L) : StateFlow<L> {
    private val published = MutableSharedFlow<L>(replay = 1, onBufferOverflow = BufferOverflow.DROP_OLDEST).apply { tryEmit(initialActors) }

    @Volatile
    override var value: L = initialActors
        private set

    override val replayCache: List<L> get() = published.replayCache

    // The collector goes through as it is, since the ones of onSubscription are only told of it by a flow that knows them.
    override suspend fun collect(collector: FlowCollector<L>): Nothing = published.collect(collector)

    /** Keeps the published instance while [actors] are the very ones it holds. Only to be called on one thread at a time. */
    fun publish(actors: L) {
        if (value.contentEquals(actors)) return
        value = actors
        published.tryEmit(actors)
    }
}
