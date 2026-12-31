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

import androidx.compose.ui.Alignment
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.types.Scale
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize
import com.pandulapeter.kubriko.types.SceneUnit
import com.pandulapeter.kubriko.types.TargetFrameRate
import kotlinx.coroutines.flow.StateFlow

/**
 * Manages the camera and viewport properties of the game.
 * This includes tracking camera position, zoom levels (scale factor), and viewport dimensions.
 */
sealed class ViewportManager(
    isLoggingEnabled: Boolean,
    instanceNameForLogging: String?,
) : Manager(
    isLoggingEnabled = isLoggingEnabled,
    instanceNameForLogging = instanceNameForLogging,
    classNameForLogging = "ViewportManager",
) {
    /**
     * The current center point of the camera in the scene.
     */
    abstract val cameraPosition: StateFlow<SceneOffset>

    /**
     * The actual size of the viewport on the screen in pixels.
     * With several `KubrikoViewport`s showing this instance, it is the size of the one that changed last; once that one
     * leaves composition or has no area anymore, the size of another one still shown.
     */
    abstract val size: StateFlow<Size>

    /**
     * The scale factor set through [setScaleFactor] / [multiplyScaleFactor] (already clamped to
     * [minimumScaleFactor]..[maximumScaleFactor]), before the adjustment the [AspectRatioMode] applies.
     */
    abstract val rawScaleFactor: StateFlow<Scale>

    /**
     * The final scale factor being applied to the scene.
     */
    abstract val scaleFactor: StateFlow<Scale>

    /**
     * The minimum allowed scale factor for the camera.
     */
    abstract val minimumScaleFactor: Float

    /**
     * The maximum allowed scale factor for the camera.
     */
    abstract val maximumScaleFactor: Float

    /**
     * The target update frequency of the game loop. Defaults to [TargetFrameRate.Limit] at 60 fps,
     * so a 120 Hz+ panel does not silently double the update/render cost for consumers that never
     * set this explicitly; a 60 Hz panel is unaffected. Can be changed at runtime via
     * [setTargetFrameRate] to, for example, lower the update rate further to save power while the
     * game is idle, or raise it back to [TargetFrameRate.DisplayDefault] for a high-refresh feel.
     */
    abstract val targetFrameRate: StateFlow<TargetFrameRate>

    /**
     * How the viewport fits the screen. Starts as the mode passed to [newInstance] and can be changed at runtime via
     * [setAspectRatioMode]; the [scaleFactor], [topLeft] and [bottomRight] follow it right away.
     */
    abstract val aspectRatioMode: StateFlow<AspectRatioMode>

    /**
     * The top-left corner coordinates of the visible area in the scene.
     */
    abstract val topLeft: StateFlow<SceneOffset>

    /**
     * The bottom-right corner coordinates of the visible area in the scene.
     */
    abstract val bottomRight: StateFlow<SceneOffset>

    /**
     * Offsets the camera by a specific amount.
     * Non-finite values are ignored.
     *
     * @param offset The amount to move the camera in screen pixels.
     */
    abstract fun addToCameraPosition(offset: Offset)

    /**
     * Moves the camera to a specific coordinate in the scene.
     * Non-finite values are ignored.
     *
     * @param position The new center position for the camera.
     */
    abstract fun setCameraPosition(position: SceneOffset)

    /**
     * Sets a new scale factor (zoom level) for the camera.
     * NaN is ignored (for a multiplication: a NaN result); infinite values are clamped like any other.
     *
     * @param scaleFactor The new scale level.
     */
    abstract fun setScaleFactor(scaleFactor: Float)

    /**
     * Multiplies the current scale factor by a given amount.
     * NaN is ignored (for a multiplication: a NaN result); infinite values are clamped like any other.
     *
     * @param scaleFactor The multiplier to apply to the current zoom level.
     */
    abstract fun multiplyScaleFactor(scaleFactor: Float)

    /**
     * Updates [targetFrameRate].
     *
     * @param targetFrameRate The new target update frequency.
     */
    abstract fun setTargetFrameRate(targetFrameRate: TargetFrameRate)

    /**
     * Updates [aspectRatioMode]. Switching to or from [AspectRatioMode.Fixed] also changes the viewport's [size], once the viewport
     * has been laid out again.
     *
     * @param aspectRatioMode The new way for the viewport to fit the screen.
     */
    abstract fun setAspectRatioMode(aspectRatioMode: AspectRatioMode)

    /**
     * Gives the instance a viewport [size] in pixels without a `KubrikoViewport` showing it, as a viewport of that size
     * would once laid out: [scaleFactor], [topLeft], and [bottomRight] follow it, and so do the Actors that sleep or draw
     * depending on what is visible. For an instance nothing shows, such as one a test ticks by hand, whose viewport is
     * otherwise zero by zero. A composed viewport replaces it with its own size whenever it is laid out.
     * Sizes that are negative or not finite are ignored.
     *
     * @param size The viewport's size in pixels.
     */
    abstract fun setHeadlessSize(size: Size)

    /**
     * Defines how the viewport should handle different screen aspect ratios.
     */
    sealed class AspectRatioMode {

        /**
         * The viewport always matches the screen's dimensions.
         */
        data object Dynamic : AspectRatioMode()

        /**
         * The viewport's width is fixed to a specific scene unit, and height is calculated based on screen aspect ratio.
         */
        data class FitHorizontal(
            val width: SceneUnit,
        ) : AspectRatioMode()

        /**
         * The viewport's height is fixed to a specific scene unit, and width is calculated based on screen aspect ratio.
         */
        data class FitVertical(
            val height: SceneUnit,
        ) : AspectRatioMode()

        /**
         * The viewport has a fixed aspect ratio and minimum width, potentially adding letterboxing. The letterbox is laid
         * out before the modifier handed to `KubrikoViewport`, which applies within it, so a modifier sizing the viewport
         * (such as `fillMaxSize`) can't keep it from forming. The [ratio] of width to height has to be
         * greater than zero: a `KubrikoViewport` throws an `IllegalArgumentException` for any other.
         */
        data class Fixed(
            val ratio: Float,
            val width: SceneUnit,
            val alignment: Alignment = Alignment.Center,
        ) : AspectRatioMode()

        /**
         * The viewport is stretched to match a specific scene size, ignoring the screen aspect ratio.
         */
        data class Stretched(
            val size: SceneSize,
        ) : AspectRatioMode()
    }

    companion object {
        /**
         * Creates a new [ViewportManager] instance.
         *
         * @param aspectRatioMode How the viewport should scale to fit the screen. Can be changed at runtime via [setAspectRatioMode].
         * @param initialScaleFactor The starting zoom level, clamped to [minimumScaleFactor]..[maximumScaleFactor] like every later change.
         * @param minimumScaleFactor The minimum zoom level allowed, applied to [initialScaleFactor], [setScaleFactor] and [multiplyScaleFactor].
         * @param maximumScaleFactor The maximum zoom level allowed, applied to [initialScaleFactor], [setScaleFactor] and [multiplyScaleFactor].
         * @param viewportEdgeBuffer An extra margin around the viewport where actors are still considered visible.
         * @param initialTargetFrameRate The initial target frame rate for updates. Can be changed at runtime via [setTargetFrameRate].
         * Defaults to a 60 fps [TargetFrameRate.Limit] rather than [TargetFrameRate.DisplayDefault], so a 120 Hz+ panel doesn't silently
         * pay double the update/render cost; pass [TargetFrameRate.DisplayDefault] explicitly for the previous uncapped behavior.
         * @param isLoggingEnabled Whether to enable logging for this manager.
         * @param instanceNameForLogging Optional name for logging purposes.
         */
        fun newInstance(
            aspectRatioMode: AspectRatioMode = AspectRatioMode.Dynamic,
            initialScaleFactor: Float = 1f,
            minimumScaleFactor: Float = 0.2f,
            maximumScaleFactor: Float = 5f,
            viewportEdgeBuffer: SceneUnit = 0f.sceneUnit,
            initialTargetFrameRate: TargetFrameRate = TargetFrameRate.Limit(60),
            isLoggingEnabled: Boolean = false,
            instanceNameForLogging: String? = null,
        ): ViewportManager = ViewportManagerImpl(
            initialAspectRatioMode = aspectRatioMode,
            initialScaleFactor = initialScaleFactor,
            minimumScaleFactor = minimumScaleFactor,
            maximumScaleFactor = maximumScaleFactor,
            viewportEdgeBuffer = viewportEdgeBuffer,
            isLoggingEnabled = isLoggingEnabled,
            instanceNameForLogging = instanceNameForLogging,
            initialTargetFrameRate = initialTargetFrameRate,
        )
    }
}
