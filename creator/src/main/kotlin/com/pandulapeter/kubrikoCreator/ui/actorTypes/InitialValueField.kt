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

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.ui.components.BufferedTextField
import com.pandulapeter.kubrikoCreator.ui.components.ColorField
import com.pandulapeter.kubrikoCreator.ui.components.LabeledSwitch
import com.pandulapeter.kubrikoCreator.ui.components.NumberField
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.audio_music_none_yet
import kubriko.creator.generated.resources.audio_sounds_none_yet
import kubriko.creator.generated.resources.block_music_choose
import kubriko.creator.generated.resources.block_sound_choose
import kubriko.creator.generated.resources.parameter_if_not_given
import kubriko.creator.generated.resources.parameter_toggle_on_if_not_given
import kubriko.creator.generated.resources.property_initial_items
import kubriko.creator.generated.resources.property_initial_value
import kubriko.creator.generated.resources.property_toggle_initially_on
import org.jetbrains.compose.resources.stringResource

/**
 * The field of what [property] starts as (a Property's or a local value's starting value), or, for a parameter
 * ([isParameter]), what it is when a call or a Send gives it nothing, of its kind.
 */
@Composable
internal fun InitialValueField(
    property: PropertyDefinition,
    choices: ReferenceChoices,
    onChange: (PropertyDefinition) -> Unit,
    isParameter: Boolean = false,
) = when (property) {
        is PropertyDefinition.Number -> NumberField(
            modifier = Modifier.fillMaxWidth(),
            label = if (isParameter) Res.string.parameter_if_not_given else Res.string.property_initial_value,
            value = property.initialValue,
            onValueChange = { onChange(property.copy(initialValue = it)) },
        )
        is PropertyDefinition.Text -> BufferedTextField(
            modifier = Modifier.fillMaxWidth(),
            value = property.initialValue,
            onValueChange = { onChange(property.copy(initialValue = it)) },
            label = stringResource(if (isParameter) Res.string.parameter_if_not_given else Res.string.property_initial_value),
        )
        is PropertyDefinition.Toggle -> LabeledSwitch(
            modifier = Modifier.fillMaxWidth(),
            label = stringResource(if (isParameter) Res.string.parameter_toggle_on_if_not_given else Res.string.property_toggle_initially_on),
            checked = property.initialValue,
            onCheckedChange = { onChange(property.copy(initialValue = it)) },
        )
        is PropertyDefinition.Color -> ColorField(
            modifier = Modifier.fillMaxWidth(),
            color = property.initialValue,
            onColorChange = { onChange(property.copy(initialValue = it)) },
        )
        is PropertyDefinition.ActorType -> ActorTypeChoice(
            actorType = property.initialValue,
            actorTypeNames = choices.actorTypeNames,
            onSelected = { onChange(property.copy(initialValue = it)) },
            isNoneOffered = true,
        )
        is PropertyDefinition.Sound -> AudioFileChoice(property.initialValue, choices.audioFiles?.sounds, Res.string.block_sound_choose, Res.string.audio_sounds_none_yet, canChooseNone = true) {
            onChange(property.copy(initialValue = it))
        }
        is PropertyDefinition.Music -> AudioFileChoice(property.initialValue, choices.audioFiles?.music, Res.string.block_music_choose, Res.string.audio_music_none_yet, canChooseNone = true) {
            onChange(property.copy(initialValue = it))
        }
        is PropertyDefinition.NumberList -> NumberListField(stringResource(Res.string.property_initial_items), property.initialValue, { onChange(property.copy(initialValue = it)) })
        is PropertyDefinition.TextList -> TextListField(stringResource(Res.string.property_initial_items), property.initialValue, { onChange(property.copy(initialValue = it)) })
        is PropertyDefinition.Scene -> SceneChoice(property.initialValue, choices.sceneNames) { onChange(property.copy(initialValue = it)) }
        is PropertyDefinition.Key -> KeyChoiceButton(key = property.initialValue, onSelected = { onChange(property.copy(initialValue = it)) })
        is PropertyDefinition.Actor, is PropertyDefinition.Place -> Unit
    }
