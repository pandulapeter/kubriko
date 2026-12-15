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
import androidx.compose.runtime.collectAsState
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneMarkerCode
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneView
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_bring_actor_to_front
import kubriko.creator.generated.resources.action_center_on_actor
import kubriko.creator.generated.resources.action_duplicate_actor
import kubriko.creator.generated.resources.action_duplicate_actors
import kubriko.creator.generated.resources.action_remove_actor
import kubriko.creator.generated.resources.action_remove_actors
import kubriko.creator.generated.resources.action_select_actors_of_type
import kubriko.creator.generated.resources.action_send_actor_to_back
import kubriko.creator.generated.resources.ic_camera
import kubriko.creator.generated.resources.ic_copy
import kubriko.creator.generated.resources.ic_delete
import kubriko.creator.generated.resources.ic_move_down
import kubriko.creator.generated.resources.ic_move_up
import kubriko.creator.generated.resources.ic_select
import kubriko.creator.generated.resources.scene_marker
import org.jetbrains.compose.resources.stringResource

/**
 * What the menus of the canvas and the Actor list offer for the Actors [actorIds] of [view] together: what moves them in
 * the Scene's order, centers the camera, or selects the others of their type only where there is one answer. The Scene
 * settings have none, what the Scene gives a Manager type can only be removed, and neither it nor an Actor that couldn't
 * be created is drawn, so there is nothing to copy or center on.
 *
 * @param duplicateOffset How far right and down the copies go, in scene units.
 */
@Composable
internal fun sceneActorActions(
    actorIds: List<String>,
    view: SceneView,
    actions: SceneEditorActions,
    managerTypeNames: Set<String>,
    duplicateOffset: Float,
): List<ContextAction> {
    // Read so that the actions follow the Actors created from the Scene's content.
    view.loadRevision.collectAsState().value
    val entries = actorIds.mapNotNull(view::entryOf).filterNot { view.isBackground(it.id) }
    if (entries.isEmpty()) return emptyList()
    val ids = entries.map { it.id }
    val single = entries.singleOrNull()?.takeIf { it.typeId !in managerTypeNames }
    val isDrawn = ids.any { view.boundsOf(it) != null }
    val typeId = entries.mapTo(HashSet()) { it.typeId }.singleOrNull()?.takeIf { isDrawn }
    val isSeveral = ids.size > 1
    return buildList {
        if (isDrawn) {
            add(ContextAction(stringResource(if (isSeveral) Res.string.action_duplicate_actors else Res.string.action_duplicate_actor), Res.drawable.ic_copy) { actions.duplicate(ids, duplicateOffset) })
        }
        if (single != null) {
            add(ContextAction(stringResource(Res.string.action_bring_actor_to_front), Res.drawable.ic_move_up, isEnabled = view.entries.lastOrNull()?.id != single.id) { actions.bringToFront(single.id) })
            add(ContextAction(stringResource(Res.string.action_send_actor_to_back), Res.drawable.ic_move_down, isEnabled = view.entries.firstOrNull()?.id != single.id) { actions.sendToBack(single.id) })
            if (isDrawn) add(ContextAction(stringResource(Res.string.action_center_on_actor), Res.drawable.ic_camera, isSeparated = true) { view.centerOn(single.id) })
        }
        if (typeId != null) {
            val typeName = if (typeId == SceneMarkerCode.NAME) stringResource(Res.string.scene_marker) else typeId
            add(ContextAction(stringResource(Res.string.action_select_actors_of_type, typeName), Res.drawable.ic_select, isSeparated = single == null) { actions.selectEveryOf(typeId) })
        }
        add(
            ContextAction(
                label = stringResource(if (isSeveral) Res.string.action_remove_actors else Res.string.action_remove_actor),
                icon = Res.drawable.ic_delete,
                isDestructive = true,
                isSeparated = isNotEmpty(),
            ) { actions.remove(ids) },
        )
    }
}
