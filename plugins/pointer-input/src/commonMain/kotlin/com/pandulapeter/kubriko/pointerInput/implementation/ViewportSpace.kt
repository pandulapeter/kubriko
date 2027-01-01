/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.pointerInput.implementation

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isFinite
import androidx.compose.ui.layout.LayoutCoordinates

/** Where a viewport is within the overlay that hears of the pointers above it, as of each event. */
internal class ViewportSpace {
    var overlay: LayoutCoordinates? = null
    var viewport: LayoutCoordinates? = null

    /** Where a [position] in the overlay is within the viewport, the same until both are laid out and while the viewport is scaled to nothing. */
    fun toViewportPosition(position: Offset): Offset {
        val overlay = overlay?.takeIf { it.isAttached } ?: return position
        val viewport = viewport?.takeIf { it.isAttached } ?: return position
        val viewportPosition = viewport.localPositionOf(overlay, position)
        return if (viewportPosition.isFinite) viewportPosition else position
    }
}
