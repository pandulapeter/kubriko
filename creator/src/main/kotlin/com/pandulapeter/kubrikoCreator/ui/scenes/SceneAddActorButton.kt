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
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneMarkerCode
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneSettingsCodeGenerator
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.SearchableChoiceButton
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_add_actor_to_scene
import kubriko.creator.generated.resources.ic_add_actor
import kubriko.creator.generated.resources.scene_add_actor_none
import kubriko.creator.generated.resources.scene_add_marker
import org.jetbrains.compose.resources.stringResource

/**
 * Places an Actor of one of [actorTypeNames], or a Marker, chosen from a list that filters once it is long, in the middle
 * of what the Scene shows ([onPlace]).
 */
@Composable
internal fun SceneAddActorButton(
    actorTypeNames: List<String>,
    onPlace: (actorTypeName: String) -> Unit,
) = SearchableChoiceButton(
    label = stringResource(Res.string.action_add_actor_to_scene),
    options = actorTypeNames,
    optionText = { placeableTypeText(it) },
    onSelected = onPlace,
    hint = if (actorTypeNames.none { it != SceneMarkerCode.NAME }) stringResource(Res.string.scene_add_actor_none) else null,
    face = { onClick -> IconActionButton(icon = Res.drawable.ic_add_actor, label = Res.string.action_add_actor_to_scene, onClick = onClick) },
)

/**
 * What a choice of what to place calls [typeId], one of [placeableActorTypesOf].
 */
@Composable
internal fun placeableTypeText(typeId: String): String = if (typeId == SceneMarkerCode.NAME) stringResource(Res.string.scene_add_marker) else typeId

/**
 * The Actor types an Actor can be placed of: [blockBuiltActorTypes] that aren't only parents, then those written by
 * hand ([handWrittenTypeIds]) that aren't block-built Actor types or Manager types ([managerTypes]) or the Scene settings
 * or Markers by name, each group in alphabetical order, the [members] of the cast, and last a Marker, if the project's classes have them
 * ([hasMarkers]).
 */
internal fun placeableActorTypesOf(handWrittenTypeIds: Set<String>, blockBuiltActorTypes: List<ActorTypeDefinition>, managerTypes: Collection<String>, hasMarkers: Boolean, members: List<String> = emptyList()): List<String> {
    val blockBuilt = blockBuiltActorTypes.mapTo(HashSet()) { it.name }
    val handWritten = handWrittenTypeIds.filter { it !in blockBuilt && it !in managerTypes && it != SceneSettingsCodeGenerator.SETTINGS_NAME && it != SceneMarkerCode.NAME }
    return blockBuiltActorTypes.filterNot { it.isOnlyParent }.map { it.name }.sorted() + handWritten.sorted() + members + listOfNotNull(SceneMarkerCode.NAME.takeIf { hasMarkers })
}

/**
 * The names of the members of the [cast] that can be placed in a Scene of [entries]: those of one of [actorTypes] that has
 * Actors, but not those the Scene has already.
 */
internal fun placeableMembersOf(cast: List<CastMemberDefinition>, actorTypes: List<ActorTypeDefinition>, entries: List<SceneActorEntry>): List<String> {
    val types = actorTypes.filterNot { it.isOnlyParent }.mapTo(HashSet()) { it.name }
    val present = entries.mapNotNullTo(HashSet()) { SceneDocument.castMemberOf(it.state) }
    return cast.filter { it.actorType in types && it.name !in present }.map { it.name }.sorted()
}
