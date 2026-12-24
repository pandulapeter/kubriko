/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.runtime.compositionLocalOf

/**
 * Whether a game played on the desktop shows its Actors' states above them, a Creator setting.
 *
 * @param onShownChange Shows or hides them, for good.
 */
internal data class StatesSetting(
    val isShown: Boolean = false,
    val onShownChange: (Boolean) -> Unit = {},
)

/**
 * The [StatesSetting] of the Creator settings, provided once above the workspace.
 */
internal val LocalStatesSetting = compositionLocalOf { StatesSetting() }
