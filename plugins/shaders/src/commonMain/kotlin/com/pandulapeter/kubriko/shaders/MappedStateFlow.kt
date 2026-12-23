/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.shaders

import kotlinx.coroutines.ExperimentalForInheritanceCoroutinesApi
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.StateFlow

/**
 * What [transform] makes of the value of [source], worked out whenever it is read, so that several flows of one source never contradict
 * it or each other.
 */
@OptIn(ExperimentalForInheritanceCoroutinesApi::class)
internal class MappedStateFlow<S, T>(
    private val source: StateFlow<S>,
    private val transform: (S) -> T,
) : StateFlow<T> {
    override val value get() = transform(source.value)
    override val replayCache get() = listOf(value)

    override suspend fun collect(collector: FlowCollector<T>): Nothing {
        var previous: Any? = NOTHING
        source.collect { sourceValue ->
            val value = transform(sourceValue)
            if (value != previous) {
                previous = value
                collector.emit(value)
            }
        }
    }

    private companion object {
        val NOTHING = Any()
    }
}
