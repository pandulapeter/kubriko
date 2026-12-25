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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.ActorAppearance
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.commands.scenes.SetActorValues
import com.pandulapeter.kubrikoCreator.sceneRuntime.ActorBodyValues
import com.pandulapeter.kubrikoCreator.scenes.ActorStateEdits
import com.pandulapeter.kubrikoCreator.ui.actorTypes.ReferenceChoices
import com.pandulapeter.kubrikoCreator.ui.components.BufferedTextField
import com.pandulapeter.kubrikoCreator.ui.components.ColorField
import com.pandulapeter.kubrikoCreator.ui.components.NumberField
import kotlinx.serialization.json.JsonElement
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.actor_type_height
import kubriko.creator.generated.resources.actor_type_width
import kubriko.creator.generated.resources.scene_inspector_cast_values
import kubriko.creator.generated.resources.scene_inspector_name
import kubriko.creator.generated.resources.scene_inspector_name_hint
import kubriko.creator.generated.resources.scene_inspector_rotation
import kubriko.creator.generated.resources.scene_inspector_scale_horizontal
import kubriko.creator.generated.resources.scene_inspector_scale_vertical
import kubriko.creator.generated.resources.scene_inspector_x
import kubriko.creator.generated.resources.scene_inspector_y
import org.jetbrains.compose.resources.stringResource

/**
 * The values of one Actor of a Scene: where it is, its size, rotation, and scale, and for a block-built Actor type, its
 * name, its color, and its Property values (with the Actor type's for those it doesn't keep itself), for a Marker, its
 * name, or for one written by hand, the other values its state keeps ([HandWrittenStateFields]).
 *
 * @param state The Actor's saved state.
 * @param definition Its Actor type, if it is block-built.
 * @param isMarker Whether it is a Marker, a named point.
 * @param appearance How Actors of its type look.
 * @param member The member of the cast it is, if any, whose own values are the cast's to change.
 * @param onChange Called with the values to change, as `set_actor_values` takes them (without the Scene and the index).
 */
@Composable
internal fun ActorInspector(
    body: ActorBodyValues,
    state: String,
    definition: ActorTypeDefinition?,
    isMarker: Boolean,
    appearance: ActorAppearance,
    onChange: (SetActorValues.Input.() -> SetActorValues.Input) -> Unit,
    onStateValueChange: (key: String, value: JsonElement, isTyped: Boolean) -> Unit,
    modifier: Modifier = Modifier,
    choices: ReferenceChoices = ReferenceChoices(),
    member: CastMemberDefinition? = null,
) = Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    if (definition != null || isMarker) {
        BufferedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = ActorStateEdits.nameOf(state).orEmpty(),
            onValueChange = { onChange { copy(name = it) } },
            label = stringResource(Res.string.scene_inspector_name),
            placeholder = stringResource(Res.string.scene_inspector_name_hint),
        )
    }
    NumberPair(
        firstLabel = stringResource(Res.string.scene_inspector_x),
        first = body.x,
        onFirstChange = { onChange { copy(x = it) } },
        secondLabel = stringResource(Res.string.scene_inspector_y),
        second = body.y,
        onSecondChange = { onChange { copy(y = it) } },
    )
    body.size?.let { (width, height) ->
        NumberPair(
            firstLabel = stringResource(Res.string.actor_type_width),
            first = width,
            onFirstChange = { onChange { copy(width = it) } },
            secondLabel = stringResource(Res.string.actor_type_height),
            second = height,
            onSecondChange = { onChange { copy(height = it) } },
            isValid = { it > 0f },
        )
        NumberField(
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(Res.string.scene_inspector_rotation),
            value = body.rotationInDegrees,
            onValueChange = { onChange { copy(rotation = it) } },
        )
        NumberPair(
            firstLabel = stringResource(Res.string.scene_inspector_scale_horizontal),
            first = body.scaleHorizontal,
            onFirstChange = { onChange { copy(scaleHorizontal = it) } },
            secondLabel = stringResource(Res.string.scene_inspector_scale_vertical),
            second = body.scaleVertical,
            onSecondChange = { onChange { copy(scaleVertical = it) } },
        )
    }
    if (definition != null) {
        if (appearance.sprite == null || appearance.tintsSprite) {
            ColorField(
                color = ActorStateEdits.colorOf(state) ?: appearance.color,
                onColorChange = { onChange { copy(color = it) } },
            )
        }
        definition.properties.filter { property -> member?.values.orEmpty().none { it.name == property.name } }.forEach { property ->
            key(property.name) {
                PropertyValueField(
                    property = property,
                    value = ActorStateEdits.propertyOf(state, property.name),
                    onChange = { value -> onChange { copy(properties = listOf(value)) } },
                    choices = choices,
                )
            }
        }
        if (!member?.values.isNullOrEmpty()) {
            Text(
                text = stringResource(Res.string.scene_inspector_cast_values, member.name, member.values.joinToString { it.name }),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    } else if (!isMarker) {
        HandWrittenStateFields(state = state, onValueChange = onStateValueChange)
    }
}
