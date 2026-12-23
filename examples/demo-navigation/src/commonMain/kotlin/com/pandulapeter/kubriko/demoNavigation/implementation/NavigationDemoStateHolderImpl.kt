/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.demoNavigation.implementation

import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.demoNavigation.implementation.managers.NavigationDemoManager
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.ViewportManager
import com.pandulapeter.kubriko.navigation.NavigationManager
import com.pandulapeter.kubriko.pointerInput.PointerInputManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

internal class NavigationDemoStateHolderImpl(
    isLoggingEnabled: Boolean,
) : NavigationDemoStateHolder {

    private val _kubriko = MutableStateFlow(
        Kubriko.newInstance(
            ViewportManager.newInstance(
                aspectRatioMode = ViewportManager.AspectRatioMode.FitVertical(height = SCENE_HEIGHT.sceneUnit),
                isLoggingEnabled = isLoggingEnabled,
                instanceNameForLogging = LOG_TAG,
            ),
            NavigationManager.newInstance(
                isLoggingEnabled = isLoggingEnabled,
                instanceNameForLogging = LOG_TAG,
            ),
            PointerInputManager.newInstance(
                isLoggingEnabled = isLoggingEnabled,
                instanceNameForLogging = LOG_TAG,
            ),
            NavigationDemoManager(),
            isLoggingEnabled = isLoggingEnabled,
            instanceNameForLogging = LOG_TAG,
        ),
    )
    override val kubriko = _kubriko.asStateFlow()

    override fun dispose() = kubriko.value.dispose()

    private companion object {
        const val SCENE_HEIGHT = 1600
    }
}

private const val LOG_TAG = "Navigation"
