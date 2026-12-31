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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.pandulapeter.kubriko.helpers.extensions.div
import com.pandulapeter.kubriko.helpers.extensions.toSceneOffset
import com.pandulapeter.kubriko.implementation.SyncStateFlow
import com.pandulapeter.kubriko.types.Scale
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneUnit
import com.pandulapeter.kubriko.types.TargetFrameRate
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.plus

internal class ViewportManagerImpl(
    initialAspectRatioMode: AspectRatioMode,
    initialScaleFactor: Float,
    override val minimumScaleFactor: Float,
    override val maximumScaleFactor: Float,
    val viewportEdgeBuffer: SceneUnit,
    isLoggingEnabled: Boolean,
    instanceNameForLogging: String?,
    initialTargetFrameRate: TargetFrameRate,
) : ViewportManager(isLoggingEnabled, instanceNameForLogging) {

    private val _targetFrameRate = MutableStateFlow(initialTargetFrameRate)
    override val targetFrameRate = _targetFrameRate.asStateFlow()
    private val _aspectRatioMode = MutableStateFlow(initialAspectRatioMode)
    override val aspectRatioMode = _aspectRatioMode.asStateFlow()
    private val _cameraPosition = MutableStateFlow(SceneOffset.Zero)
    override val cameraPosition = _cameraPosition.asStateFlow()
    private val _size = MutableStateFlow(Size.Zero)
    override val size = _size.asStateFlow()
    val scaleFactorMultiplier = MutableStateFlow(Scale.Unit)
    private val _scaleFactor = initialScaleFactor.coerceAtLeast(minimumScaleFactor).coerceAtMost(maximumScaleFactor).let { MutableStateFlow(Scale(it, it)) }
    override val rawScaleFactor by autoInitializingLazy {
        _scaleFactor.asStateFlow()
    }
    override val scaleFactor by autoInitializingLazy {
        val combinedFlow = combine(rawScaleFactor, scaleFactorMultiplier) { raw, multiplier ->
            raw * multiplier
        }.stateIn(scope + Dispatchers.Main, SharingStarted.WhileSubscribed(), Scale.Unit)

        SyncStateFlow(combinedFlow, _scaleFactor, scaleFactorMultiplier, getSyncValue = ::currentScaleFactor)
    }
    override val topLeft by autoInitializingLazy {
        val combinedFlow = combine(cameraPosition, size, scaleFactor) { viewportCenter, viewportSize, scale ->
            Offset.Zero.toSceneOffset(
                viewportCenter = viewportCenter,
                viewportSize = viewportSize,
                viewportScaleFactor = scale,
            )
        }.stateIn(scope + Dispatchers.Main, SharingStarted.WhileSubscribed(), SceneOffset.Zero)
        SyncStateFlow(combinedFlow, cameraPosition, size, scaleFactor) {
            Offset.Zero.toSceneOffset(
                viewportCenter = cameraPosition.value,
                viewportSize = size.value,
                viewportScaleFactor = scaleFactor.value,
            )
        }
    }
    override val bottomRight by autoInitializingLazy {
        val combinedFlow = combine(cameraPosition, size, scaleFactor) { viewportCenter, viewportSize, scale ->
            Offset(viewportSize.width, viewportSize.height).toSceneOffset(
                viewportCenter = viewportCenter,
                viewportSize = viewportSize,
                viewportScaleFactor = scale,
            )
        }.stateIn(scope + Dispatchers.Main, SharingStarted.WhileSubscribed(), SceneOffset.Zero)
        SyncStateFlow(combinedFlow, cameraPosition, size, scaleFactor) {
            val currentSize = size.value
            Offset(currentSize.width, currentSize.height).toSceneOffset(
                viewportCenter = cameraPosition.value,
                viewportSize = currentSize,
                viewportScaleFactor = scaleFactor.value,
            )
        }
    }

    /**
     * The same value as `scaleFactor.value`, for per-frame engine reads: the generic [SyncStateFlow] getter hands out a
     * boxed [Scale], while this returns it unboxed.
     */
    fun currentScaleFactor() = _scaleFactor.value * scaleFactorMultiplier.value

    override fun addToCameraPosition(offset: Offset) {
        // Not finite either where the aspect ratio mode's scale is zero, as it is until the viewport has a size.
        val sceneOffset = SceneOffset(offset / currentScaleFactor())
        if (!sceneOffset.x.raw.isFinite() || !sceneOffset.y.raw.isFinite()) return
        _cameraPosition.update { currentValue -> currentValue + sceneOffset }
    }

    override fun setCameraPosition(position: SceneOffset) {
        if (!position.x.raw.isFinite() || !position.y.raw.isFinite()) return
        _cameraPosition.update { position }
    }

    override fun setScaleFactor(scaleFactor: Float) {
        if (scaleFactor.isNaN()) return
        _scaleFactor.update {
            scaleFactor.coerceIn(minimumScaleFactor, maximumScaleFactor).let { adjustedScaleFactor ->
                Scale(
                    horizontal = adjustedScaleFactor,
                    vertical = adjustedScaleFactor,
                )
            }
        }
    }

    override fun multiplyScaleFactor(scaleFactor: Float) = _scaleFactor.update { currentValue ->
        val horizontal = currentValue.horizontal * scaleFactor
        val vertical = currentValue.vertical * scaleFactor
        if (horizontal.isNaN() || vertical.isNaN()) {
            currentValue
        } else {
            Scale(
                horizontal = horizontal.coerceIn(minimumScaleFactor, maximumScaleFactor),
                vertical = vertical.coerceIn(minimumScaleFactor, maximumScaleFactor),
            )
        }
    }

    override fun setTargetFrameRate(targetFrameRate: TargetFrameRate) = _targetFrameRate.update { targetFrameRate }

    override fun setAspectRatioMode(aspectRatioMode: AspectRatioMode) {
        _aspectRatioMode.update { aspectRatioMode }
        updateScaleFactorMultiplier()
    }

    override fun setHeadlessSize(size: Size) {
        if (!size.width.isFinite() || !size.height.isFinite() || size.width < 0f || size.height < 0f) return
        onViewportSizeChanged(size.width, size.height)
    }

    fun updateSize(size: Size) = _size.update { size }

    /**
     * The scale changes before the size, so that a tick on another thread that has read the new size reads its scale too.
     */
    fun onViewportSizeChanged(widthPx: Float, heightPx: Float) {
        val size = Size(widthPx, heightPx)
        scaleFactorMultiplier.value = scaleFactorMultiplierOf(size, _aspectRatioMode.value)
        updateSize(size)
        updateScaleFactorMultiplier()
    }

    /**
     * Calculated again if the size or the mode changes meanwhile: they may do so at the same time, on different threads.
     */
    private fun updateScaleFactorMultiplier() {
        do {
            val size = _size.value
            val mode = _aspectRatioMode.value
            scaleFactorMultiplier.value = scaleFactorMultiplierOf(size, mode)
        } while (size != _size.value || mode != _aspectRatioMode.value)
    }

    private fun scaleFactorMultiplierOf(size: Size, mode: AspectRatioMode) = when (mode) {
        AspectRatioMode.Dynamic -> Scale.Unit
        is AspectRatioMode.FitHorizontal -> (size.width / mode.width.raw).let { Scale(it, it) }
        is AspectRatioMode.FitVertical -> (size.height / mode.height.raw).let { Scale(it, it) }
        is AspectRatioMode.Fixed -> (size.width / mode.width.raw).let { Scale(it, it) }
        is AspectRatioMode.Stretched -> Scale(
            horizontal = size.width / mode.size.width.raw,
            vertical = size.height / mode.size.height.raw,
        )
    }
}
