/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.implementation

import kotlinx.coroutines.ExperimentalForInheritanceCoroutinesApi
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.FlowCollector
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlin.concurrent.Volatile

/**
 * A custom StateFlow wrapper that intercepts `.value` reads to calculate them synchronously.
 * This prevents 1-frame asynchronous lag when the engine reads combined viewport bounds.
 *
 * Calculating a value of a value class boxes it, on every read. Naming the [inputs] the calculation reads avoids that:
 * the last result is then handed out again for as long as each of them still holds the very object it was calculated
 * from, which a `MutableStateFlow` does until its value changes. They have to be everything [getSyncValue] reads.
 */
@OptIn(ExperimentalForInheritanceCoroutinesApi::class)
internal class SyncStateFlow<T>(
    private val delegate: StateFlow<T>,
    private vararg val inputs: StateFlow<*>,
    private val getSyncValue: () -> T,
) : StateFlow<T> {

    @Volatile
    private var lastResult: Result<T>? = null

    override val replayCache: List<T> get() = listOf(value)

    /**
     * The delegate only schedules the emissions: every emitted value, the first one included, is the synchronously
     * computed current one, so collectors never see the delegate's placeholder.
     */
    override suspend fun collect(collector: FlowCollector<T>): Nothing {
        delegate.map { value }.distinctUntilChanged().collect(collector)
        awaitCancellation()
    }

    override val value: T
        get() {
            if (inputs.isEmpty()) return getSyncValue()
            val result = lastResult
            if (result != null && result.isCalculatedFrom(inputs)) return result.value
            // Read before the calculation, so a change that lands during it is seen by the next read.
            val inputValues = arrayOfNulls<Any?>(inputs.size)
            for (index in inputs.indices) inputValues[index] = inputs[index].value
            return getSyncValue().also { lastResult = Result(inputValues, it) }
        }

    /** A calculated [value] with the objects its inputs held; never changed once made, so threads can share it. */
    private class Result<T>(private val inputValues: Array<Any?>, val value: T) {

        fun isCalculatedFrom(inputs: Array<out StateFlow<*>>): Boolean {
            for (index in inputs.indices) {
                if (inputs[index].value !== inputValues[index]) return false
            }
            return true
        }
    }
}
