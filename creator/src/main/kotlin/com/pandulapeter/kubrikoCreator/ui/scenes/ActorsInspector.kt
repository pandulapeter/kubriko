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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.commands.scenes.ActorValueChanges
import com.pandulapeter.kubrikoCreator.ui.actorTypes.ReferenceChoices
import com.pandulapeter.kubrikoCreator.ui.components.ColorField
import com.pandulapeter.kubrikoCreator.ui.components.NumberField
import com.pandulapeter.kubrikoCreator.ui.components.WithTooltip
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.actor_type_height
import kubriko.creator.generated.resources.actor_type_width
import kubriko.creator.generated.resources.scene_inspector_mixed
import kubriko.creator.generated.resources.scene_inspector_rotation
import kubriko.creator.generated.resources.scene_inspector_scale_horizontal
import kubriko.creator.generated.resources.scene_inspector_scale_vertical
import kubriko.creator.generated.resources.scene_inspector_shared_position_hint
import kubriko.creator.generated.resources.scene_inspector_x
import kubriko.creator.generated.resources.scene_inspector_y
import org.jetbrains.compose.resources.stringResource

/**
 * The values several selected Actors share ([values]), a field empty but for saying so where they differ; what is set in
 * one goes to all of them. Their names, and the values of those written by hand besides their bodies, are each one's own.
 *
 * @param onChange Called with the values to change for each Actor.
 */
@Composable
internal fun ActorsInspector(
    values: SharedActorValues,
    onChange: (ActorValueChanges.() -> ActorValueChanges) -> Unit,
    modifier: Modifier = Modifier,
    choices: ReferenceChoices = ReferenceChoices(),
) = Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    val mixed = stringResource(Res.string.scene_inspector_mixed)
    values.position?.let { (x, y) ->
        WithTooltip(label = stringResource(Res.string.scene_inspector_shared_position_hint)) {
            NumberPair(
                firstLabel = stringResource(Res.string.scene_inspector_x),
                first = x.value,
                onFirstChange = { onChange { copy(x = it) } },
                secondLabel = stringResource(Res.string.scene_inspector_y),
                second = y.value,
                onSecondChange = { onChange { copy(y = it) } },
            )
        }
    }
    values.box?.let { box ->
        NumberPair(
            firstLabel = stringResource(Res.string.actor_type_width),
            first = box.width.value,
            onFirstChange = { onChange { copy(width = it) } },
            secondLabel = stringResource(Res.string.actor_type_height),
            second = box.height.value,
            onSecondChange = { onChange { copy(height = it) } },
            isValid = { it > 0f },
        )
        NumberField(
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(Res.string.scene_inspector_rotation),
            value = box.rotationInDegrees.value,
            onValueChange = { onChange { copy(rotation = it) } },
            placeholder = mixed,
        )
        NumberPair(
            firstLabel = stringResource(Res.string.scene_inspector_scale_horizontal),
            first = box.scaleHorizontal.value,
            onFirstChange = { onChange { copy(scaleHorizontal = it) } },
            secondLabel = stringResource(Res.string.scene_inspector_scale_vertical),
            second = box.scaleVertical.value,
            onSecondChange = { onChange { copy(scaleVertical = it) } },
        )
    }
    values.color?.let { color ->
        ColorField(
            color = color.value,
            onColorChange = { onChange { copy(color = it) } },
            placeholder = mixed,
        )
    }
    values.properties.forEach { property ->
        key(property.definition.name) {
            PropertyValueField(
                property = property.definition,
                value = null,
                isMixed = property.isMixed,
                onChange = { value -> onChange { copy(properties = listOf(value)) } },
                choices = choices,
            )
        }
    }
}
