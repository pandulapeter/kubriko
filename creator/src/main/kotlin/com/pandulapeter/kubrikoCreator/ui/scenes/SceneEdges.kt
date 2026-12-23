/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.scenes

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import com.pandulapeter.kubrikoCreator.project.AspectRatio
import com.pandulapeter.kubrikoCreator.project.GameSettings
import com.pandulapeter.kubrikoCreator.scenes.SceneSettingsState

/**
 * Where a Scene ends and what the game shows of it first, in scene units, which the canvas draws as lines.
 *
 * @param bounds The bounds of the Scene settings, which Blocks call the Scene's edges, or null for a Scene without
 *   settings, whose edges are those of the game's view.
 * @param view What the game shows as the Scene starts, or null when that isn't known, or is the [bounds].
 * @param isViewOfWindow Whether the [view] depends on the window's size, so that it is the one of a desktop game's window as it
 *   opens.
 */
internal data class SceneEdges(
    val bounds: Rect?,
    val view: Rect?,
    val isViewOfWindow: Boolean = false,
) {
    /**
     * What to show to a user who looks for the Scene: its bounds, or else what the game shows first.
     */
    val framed: Rect? get() = bounds ?: view
}

/**
 * The edges of a Scene with [settings] (null without any) in a game with [game]'s settings (null while they aren't known).
 *
 * @param pixelsPerDp How many pixels the display the game would open on has for each dp, since a game without an aspect
 *   ratio shows a scene unit for each pixel.
 */
internal fun sceneEdgesOf(settings: SceneSettingsState.Values?, game: GameSettings?, pixelsPerDp: Float): SceneEdges {
    val bounds = settings?.let { centeredRect(Offset(it.x, it.y), Size(it.width, it.height)) }
    if (game == null || settings?.fitsView == true) return SceneEdges(bounds, view = null)
    val size = when (game.aspectRatio) {
        AspectRatio.DYNAMIC -> Size(WINDOW_WIDTH * pixelsPerDp, WINDOW_HEIGHT * pixelsPerDp)
        AspectRatio.FIT_HORIZONTAL -> Size(game.viewportWidth, game.viewportWidth * WINDOW_HEIGHT / WINDOW_WIDTH)
        AspectRatio.FIT_VERTICAL -> Size(game.viewportHeight * WINDOW_WIDTH / WINDOW_HEIGHT, game.viewportHeight)
        AspectRatio.FIXED, AspectRatio.STRETCHED -> Size(game.viewportWidth, game.viewportHeight)
    }
    return SceneEdges(
        bounds = bounds,
        view = centeredRect(Offset(settings?.cameraX ?: 0f, settings?.cameraY ?: 0f), size),
        isViewOfWindow = game.aspectRatio != AspectRatio.FIXED && game.aspectRatio != AspectRatio.STRETCHED,
    )
}

private fun centeredRect(center: Offset, size: Size) = Rect(Offset(center.x - size.width / 2, center.y - size.height / 2), size)

/**
 * The inside of the window a desktop game opens, in dp: Compose's default size without its title bar.
 */
private const val WINDOW_WIDTH = 800f
private const val WINDOW_HEIGHT = 570f
