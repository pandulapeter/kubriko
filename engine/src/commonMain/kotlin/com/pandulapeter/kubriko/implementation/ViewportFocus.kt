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

/**
 * Whether any of the `KubrikoViewport`s attached to a StateManager is focused. Kept apart from [AttachedViewports], since
 * several instances may share one StateManager: it is unfocused only when none of their viewports is left or focused.
 * Only touched from the UI thread.
 */
internal class ViewportFocus(
    private val updateFocus: (Boolean) -> Unit,
) {
    /** Null until the viewport reports its focus. */
    private val focusByViewport = mutableMapOf<AttachedViewports.Viewport, Boolean?>()

    fun attach(viewport: AttachedViewports.Viewport) {
        focusByViewport[viewport] = null
    }

    fun detach(viewport: AttachedViewports.Viewport) {
        focusByViewport.remove(viewport)
        // One that has not reported its focus yet is about to.
        if (null !in focusByViewport.values) {
            updateFocus(true in focusByViewport.values)
        }
    }

    fun onFocusChanged(viewport: AttachedViewports.Viewport, isFocused: Boolean) {
        focusByViewport[viewport] = isFocused
        updateFocus(true in focusByViewport.values)
    }
}
