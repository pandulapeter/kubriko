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
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * A `StateFlow` of actors that tells lists apart by the instances in them. An ordinary one ignores a list that equals the one
 * before, but an actor that overrides `equals` may have been replaced by an equal one, which everyone has to follow from now on.
 */
@OptIn(ExperimentalForInheritanceCoroutinesApi::class)
internal class ActorListFlow<L : List<*>>(initialActors: L) : StateFlow<L> {

    private class Published<L>(val actors: L)

    private val published = MutableStateFlow(Published(initialActors))

    override val value: L get() = published.value.actors

    override val replayCache: List<L> get() = listOf(value)

    override suspend fun collect(collector: FlowCollector<L>): Nothing = published.collect { collector.emit(it.actors) }

    /** Keeps the published instance while [actors] are the very ones it holds. */
    fun publish(actors: L) {
        if (!value.contentEquals(actors)) published.value = Published(actors)
    }
}
