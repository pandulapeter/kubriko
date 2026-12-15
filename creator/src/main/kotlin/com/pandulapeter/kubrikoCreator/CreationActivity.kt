/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator

import com.pandulapeter.kubrikoCreator.template.CreationProgress
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.time.TimeMark

/**
 * How one creation of a project is coming along. Each creation has its own, so what one that was cancelled still reports
 * reaches nothing that is shown.
 */
internal class CreationActivity(
    val startedAt: TimeMark,
) {
    private val _progress = MutableStateFlow<CreationProgress?>(null)

    /**
     * What the creation does now, or null before it says so.
     */
    val progress: StateFlow<CreationProgress?> = _progress.asStateFlow()

    /**
     * Follows the creation, from any thread.
     */
    fun report(progress: CreationProgress) {
        _progress.value = progress
    }
}
