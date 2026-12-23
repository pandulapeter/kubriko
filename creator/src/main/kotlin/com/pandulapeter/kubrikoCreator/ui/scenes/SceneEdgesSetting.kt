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

import androidx.compose.runtime.compositionLocalOf

/**
 * Whether the Scene editor draws the Scene's edges and what the game shows first ([SceneEdges]), a Creator setting.
 *
 * @param onShownChange Shows or hides them, for good.
 */
internal data class SceneEdgesSetting(
    val isShown: Boolean,
    val onShownChange: (Boolean) -> Unit,
)

/**
 * The [SceneEdgesSetting] of the Creator settings, provided once above the workspace.
 */
internal val LocalSceneEdgesSetting = compositionLocalOf { SceneEdgesSetting(isShown = true, onShownChange = {}) }
