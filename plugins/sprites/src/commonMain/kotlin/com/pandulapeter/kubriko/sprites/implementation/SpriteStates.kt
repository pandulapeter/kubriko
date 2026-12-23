/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.sprites.implementation

import com.pandulapeter.kubriko.sprites.SpriteResource
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.updateAndGet

/**
 * The [SpriteState] of every sprite that was asked for and not unloaded since. All of them are in one map, changed in single
 * steps, so that sprites can be asked for, loaded, and unloaded on any thread.
 */
internal class SpriteStates {
    private val states = MutableStateFlow(persistentMapOf<SpriteResource, SpriteState>())

    val all: StateFlow<PersistentMap<SpriteResource, SpriteState>> = states.asStateFlow()

    /** The state of [resource], or null if it is not asked for. Allocates nothing. */
    operator fun get(resource: SpriteResource): SpriteState? = states.value[resource]

    /** Returns the state [resource] is now in to the one caller that has to load it, and null to every other one. */
    fun startLoading(resource: SpriteResource): SpriteState.Loading? {
        val loading = SpriteState.Loading()
        val current = states.updateAndGet { if (resource in it) it else it.putting(resource, loading) }
        return loading.takeIf { current[resource] === it }
    }

    /** Moves [resource] on from [expected] and returns true, or false if it was unloaded or has moved on already. */
    fun replace(resource: SpriteResource, expected: SpriteState, replacement: SpriteState): Boolean {
        val current = states.updateAndGet { if (it[resource] === expected) it.putting(resource, replacement) else it }
        return current[resource] === replacement
    }

    /** Forgets [resource], whatever state it is in. */
    fun remove(resource: SpriteResource) = states.update { it.removing(resource) }
}
