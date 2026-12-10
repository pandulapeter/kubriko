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
    private val _fps = MutableStateFlow(0f)
    override val fps = _fps.asStateFlow()
    private val _totalRuntimeInMilliseconds = MutableStateFlow(0L)
    override val totalRuntimeInMilliseconds = _totalRuntimeInMilliseconds.asStateFlow()
    /**
     * The per-tick Canvas invalidation signal (see [Layers]): a
     * primitive Compose snapshot state written directly here, so consumers read it without the
     * boxed-Long StateFlow emission + collectAsState dispatch a flow-based read would cost every tick.
     * totalRuntimeInMilliseconds stays a StateFlow purely as public API.
     */
    private val _gameTime = mutableLongStateOf(0L)
    internal val gameTime: State<Long> get() = _gameTime
    private val _activeRuntimeInMilliseconds = MutableStateFlow(0L)
    override val activeRuntimeInMilliseconds = _activeRuntimeInMilliseconds.asStateFlow()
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
            _activeRuntimeInMilliseconds.value += deltaTimeInMilliseconds
        }
        _totalRuntimeInMilliseconds.value += deltaTimeInMilliseconds
        _gameTime.longValue = _totalRuntimeInMilliseconds.value
        fpsFrameCount++
        fpsAccumulatedTimeMs += deltaTimeInMilliseconds
        if (fpsAccumulatedTimeMs >= FPS_SAMPLE_INTERVAL_MS) {
            val fps = fpsFrameCount * 1000f / fpsAccumulatedTimeMs
            // Setting an equal value changes nothing, but would box it first.
            if (fps != _fps.value) {
                _fps.value = fps
            }
            fpsFrameCount = 0
            fpsAccumulatedTimeMs = 0L
        }
    }

    companion object {
        private const val FPS_SAMPLE_INTERVAL_MS = 100L
    }
}
