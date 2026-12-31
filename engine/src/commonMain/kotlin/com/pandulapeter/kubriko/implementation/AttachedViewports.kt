/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.implementation

import androidx.compose.ui.geometry.Size

/**
 * The `KubrikoViewport`s showing one instance: their frames move one [timeline] on, and the instance's size is that of
 * the one that changed last, among those that have an area while any does. Their focus goes on to [ViewportFocus]. Only
 * touched from the UI thread.
 *
 * @param focus The focus of the instance's StateManager.
 * @param updateSize Receives the width and the height of the instance's viewport in pixels.
 */
internal class AttachedViewports(
    private val focus: ViewportFocus,
    private val updateSize: (Float, Float) -> Unit,
) {
    class Viewport {
        internal var size: Size? = null
    }

    val timeline = TickTimeline()

    /** Ordered by when their size changed last, the ones without a size first. */
    private val viewports = mutableListOf<Viewport>()
    private var viewportGivingSize: Viewport? = null

    fun attach(viewport: Viewport) {
        viewports.add(0, viewport)
        focus.attach(viewport)
    }

    fun detach(viewport: Viewport) {
        viewports.remove(viewport)
        if (viewports.isEmpty()) {
            timeline.restart()
        }
        focus.detach(viewport)
        if (viewportGivingSize === viewport) {
            applySize()
        }
    }

    fun onFocusChanged(viewport: Viewport, isFocused: Boolean) = focus.onFocusChanged(viewport, isFocused)

    fun onSizeChanged(viewport: Viewport, width: Float, height: Float) {
        viewport.size = Size(width, height)
        if (viewports.remove(viewport)) {
            viewports.add(viewport)
            applySize()
        }
    }

    private fun applySize() {
        viewportGivingSize = viewports.lastOrNull { it.size?.isEmpty() == false } ?: viewports.lastOrNull { it.size != null }
        viewportGivingSize?.size?.let { updateSize(it.width, it.height) }
    }
}
