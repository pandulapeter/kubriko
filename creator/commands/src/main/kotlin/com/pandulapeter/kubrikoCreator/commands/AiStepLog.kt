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

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * The newest tool calls of AI clients, oldest first, each numbered once.
 */
internal class AiStepLog {
    private val _steps = MutableStateFlow(emptyList<AiStep>())
    val steps: StateFlow<List<AiStep>> = _steps.asStateFlow()
    private var nextId = 0

    fun newId() = nextId++

    fun continueFrom(next: Int) {
        if (next > nextId) nextId = next
    }

    /**
     * Shows [step], in the place of the one with its number if there is one.
     */
    fun publish(step: AiStep) = _steps.update { steps ->
        (if (steps.any { it.id == step.id }) steps.map { if (it.id == step.id) step else it } else steps + step).takeLast(MAXIMUM_COUNT)
    }

    private companion object {
        const val MAXIMUM_COUNT = 500
    }
}
