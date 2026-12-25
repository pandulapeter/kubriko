/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.commands.actorTypes.SetMovement
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.LabeledSwitch
import com.pandulapeter.kubrikoCreator.ui.components.PanelHeader
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_use_inherited_sleeping
import kubriko.creator.generated.resources.action_use_inherited_solid
import kubriko.creator.generated.resources.action_use_inherited_staying
import kubriko.creator.generated.resources.actor_type_movement
import kubriko.creator.generated.resources.actor_type_sleeps
import kubriko.creator.generated.resources.actor_type_sleeps_off
import kubriko.creator.generated.resources.actor_type_sleeps_on
import kubriko.creator.generated.resources.actor_type_solid
import kubriko.creator.generated.resources.actor_type_solid_off
import kubriko.creator.generated.resources.actor_type_solid_on
import kubriko.creator.generated.resources.actor_type_stays_between_scenes
import kubriko.creator.generated.resources.actor_type_stays_between_scenes_off
import kubriko.creator.generated.resources.actor_type_stays_between_scenes_on
import kubriko.creator.generated.resources.actor_type_stays_inside_scene
import kubriko.creator.generated.resources.actor_type_stays_inside_scene_off
import kubriko.creator.generated.resources.actor_type_stays_inside_scene_on
import kubriko.creator.generated.resources.ic_velocity
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * How an Actor type's Actors move by themselves: whether they stay inside the Scene's bounds, are solid, sleep far off
 * screen, and stay when the Scene changes, each with what that means.
 */
@Composable
internal fun MovementColumn(
    definition: ActorTypeDefinition,
    family: ActorTypeFamily?,
    onChange: (SetMovement.Input) -> Unit,
    modifier: Modifier = Modifier,
) = Column(
    modifier = modifier,
) {
    PanelHeader(
        icon = Res.drawable.ic_velocity,
        accent = Accent.CAST,
        title = stringResource(Res.string.actor_type_movement),
    )
    Column(
        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        LabeledSwitch(
            label = stringResource(Res.string.actor_type_stays_inside_scene),
            checked = definition.staysInsideScene,
            onCheckedChange = { onChange(SetMovement.Input(definition.name, staysInsideScene = it)) },
        )
        Explanation(if (definition.staysInsideScene) Res.string.actor_type_stays_inside_scene_on else Res.string.actor_type_stays_inside_scene_off)
        val isSolid = family?.isSolid(definition.name) ?: (definition.isSolid == true)
        InheritedPartRow(
            parent = family?.parentOf(definition.name),
            useInherited = Res.string.action_use_inherited_solid,
            onInherited = { onChange(SetMovement.Input(definition.name, inheritsSolid = true)) }.takeIf { definition.isSolid != null },
        ) {
            LabeledSwitch(
                label = stringResource(Res.string.actor_type_solid),
                checked = isSolid,
                onCheckedChange = { onChange(SetMovement.Input(definition.name, isSolid = it)) },
            )
        }
        Explanation(if (isSolid) Res.string.actor_type_solid_on else Res.string.actor_type_solid_off)
        val sleeps = family?.sleepsFarAway(definition.name) ?: (definition.sleepsFarAway == true)
        InheritedPartRow(
            parent = family?.parentOf(definition.name),
            useInherited = Res.string.action_use_inherited_sleeping,
            onInherited = { onChange(SetMovement.Input(definition.name, inheritsSleeping = true)) }.takeIf { definition.sleepsFarAway != null },
        ) {
            LabeledSwitch(
                label = stringResource(Res.string.actor_type_sleeps),
                checked = sleeps,
                onCheckedChange = { onChange(SetMovement.Input(definition.name, sleepsFarAway = it)) },
            )
        }
        Explanation(if (sleeps) Res.string.actor_type_sleeps_on else Res.string.actor_type_sleeps_off)
        val stays = family?.staysBetweenScenes(definition.name) ?: (definition.staysBetweenScenes == true)
        InheritedPartRow(
            parent = family?.parentOf(definition.name),
            useInherited = Res.string.action_use_inherited_staying,
            onInherited = { onChange(SetMovement.Input(definition.name, inheritsStaying = true)) }.takeIf { definition.staysBetweenScenes != null },
        ) {
            LabeledSwitch(
                label = stringResource(Res.string.actor_type_stays_between_scenes),
                checked = stays,
                onCheckedChange = { onChange(SetMovement.Input(definition.name, staysBetweenScenes = it)) },
            )
        }
        Explanation(if (stays) Res.string.actor_type_stays_between_scenes_on else Res.string.actor_type_stays_between_scenes_off)
    }
}

@Composable
private fun Explanation(text: StringResource) = Text(
    text = stringResource(text),
    style = MaterialTheme.typography.bodySmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)
