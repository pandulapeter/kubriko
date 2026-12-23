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

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_hide_scene_edges
import kubriko.creator.generated.resources.action_show_scene_edges
import kubriko.creator.generated.resources.ic_edge

/**
 * Shows and hides the Scene's edges and what the game shows first ([LocalSceneEdgesSetting]).
 */
@Composable
internal fun SceneEdgesButton() {
    val setting = LocalSceneEdgesSetting.current
    IconActionButton(
        icon = Res.drawable.ic_edge,
        label = if (setting.isShown) Res.string.action_hide_scene_edges else Res.string.action_show_scene_edges,
        onClick = { setting.onShownChange(!setting.isShown) },
        tint = if (setting.isShown) MaterialTheme.colorScheme.primary else LocalContentColor.current,
    )
}
