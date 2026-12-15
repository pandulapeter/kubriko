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

import androidx.compose.runtime.Composable
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_add_actor_here
import kubriko.creator.generated.resources.action_select_all_actors
import kubriko.creator.generated.resources.action_zoom_to_fit
import kubriko.creator.generated.resources.ic_add_actor
import kubriko.creator.generated.resources.ic_fit_screen
import kubriko.creator.generated.resources.ic_select
import kubriko.creator.generated.resources.ic_settings
import kubriko.creator.generated.resources.scene_add_actor_none
import kubriko.creator.generated.resources.scene_settings_title
import org.jetbrains.compose.resources.stringResource

/**
 * What the canvas's menu offers on empty space: placing an Actor of one of [placeableTypes] there ([onPlace]), and what
 * is about the whole Scene.
 */
@Composable
internal fun sceneSpaceActions(
    placeableTypes: List<String>,
    onPlace: (actorTypeName: String) -> Unit,
    onSelectAll: () -> Unit,
    onZoomToFit: () -> Unit,
    onOpenSceneSettings: () -> Unit,
): List<ContextAction> = listOf(
    ContextAction(
        label = stringResource(Res.string.action_add_actor_here),
        icon = Res.drawable.ic_add_actor,
        description = if (placeableTypes.isEmpty()) stringResource(Res.string.scene_add_actor_none) else null,
        children = placeableTypes.map { name -> ContextAction(placeableTypeText(name)) { onPlace(name) } },
        isEnabled = placeableTypes.isNotEmpty(),
    ),
    ContextAction(stringResource(Res.string.action_select_all_actors), Res.drawable.ic_select, isSeparated = true, onClick = onSelectAll),
    ContextAction(stringResource(Res.string.action_zoom_to_fit), Res.drawable.ic_fit_screen, onClick = onZoomToFit),
    ContextAction(stringResource(Res.string.scene_settings_title), Res.drawable.ic_settings, isSeparated = true, onClick = onOpenSceneSettings),
)
