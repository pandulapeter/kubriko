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

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.KubrikoImpl
import com.pandulapeter.kubriko.implementation.getPlatform
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal class MetadataManagerImpl(
    isLoggingEnabled: Boolean,
    instanceNameForLogging: String?,
) : MetadataManager(isLoggingEnabled, instanceNameForLogging) {

    private lateinit var stateManager: StateManager
    private val _fps = mutableFloatStateOf(0f)
    override val fps get() = _fps.floatValue
    private val _totalRuntimeInMilliseconds = mutableLongStateOf(0L)
    override val totalRuntimeInMilliseconds get() = _totalRuntimeInMilliseconds.longValue

    /**
     * The per-tick Canvas invalidation signal (see [Layers]).
     */
    internal val gameTime: State<Long> get() = _totalRuntimeInMilliseconds
    private val _activeRuntimeInMilliseconds = mutableLongStateOf(0L)
    override val activeRuntimeInMilliseconds get() = _activeRuntimeInMilliseconds.longValue
    private val _maximumDisplayRefreshRate = MutableStateFlow<Float?>(null)
    override val maximumDisplayRefreshRate = _maximumDisplayRefreshRate.asStateFlow()
    override val platform by lazy { getPlatform() }
    private var fpsFrameCount = 0
    private var fpsAccumulatedTimeMs = 0L

    override fun onInitialize(kubriko: Kubriko) {
        stateManager = (kubriko as KubrikoImpl).stateManager
    }

    internal fun updateMaximumDisplayRefreshRateInternal(maximumDisplayRefreshRate: Float?) {
        _maximumDisplayRefreshRate.value = maximumDisplayRefreshRate
    }

    override fun onUpdate(deltaTimeInMilliseconds: Int) {
        if (stateManager.isRunning.value) {
            _activeRuntimeInMilliseconds.longValue += deltaTimeInMilliseconds
        }
        _totalRuntimeInMilliseconds.longValue += deltaTimeInMilliseconds
        fpsFrameCount++
        fpsAccumulatedTimeMs += deltaTimeInMilliseconds
        if (fpsAccumulatedTimeMs >= FPS_SAMPLE_INTERVAL_MS) {
            _fps.floatValue = fpsFrameCount * 1000f / fpsAccumulatedTimeMs
            fpsFrameCount = 0
            fpsAccumulatedTimeMs = 0L
        }
    }

    companion object {
        private const val FPS_SAMPLE_INTERVAL_MS = 100L
    }
}
