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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.AudioFiles
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.scenes.ActorValueChanges
import com.pandulapeter.kubrikoCreator.ui.actorTypes.ActorTypeChoice
import com.pandulapeter.kubrikoCreator.ui.actorTypes.AudioFileChoice
import com.pandulapeter.kubrikoCreator.ui.actorTypes.NumberListField
import com.pandulapeter.kubrikoCreator.ui.actorTypes.ReferenceChoices
import com.pandulapeter.kubrikoCreator.ui.actorTypes.TextListField
import com.pandulapeter.kubrikoCreator.ui.components.BufferedTextField
import com.pandulapeter.kubrikoCreator.ui.components.ColorField
import com.pandulapeter.kubrikoCreator.ui.components.LabeledSwitch
import com.pandulapeter.kubrikoCreator.ui.components.NumberField
import kotlinx.serialization.json.JsonElement
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.audio_music_none_yet
import kubriko.creator.generated.resources.audio_sounds_none_yet
import kubriko.creator.generated.resources.block_music_choose
import kubriko.creator.generated.resources.block_sound_choose
import kubriko.creator.generated.resources.scene_inspector_mixed
import kubriko.creator.generated.resources.scene_inspector_mixed_value
import org.jetbrains.compose.resources.stringResource

/**
 * The value of [property] that a Scene keeps ([value]), or its starting value while it keeps none, labeled with [label].
 *
 * @param isMixed Whether the Actors it is the value of have different ones, so that none is shown, and what is set goes
 *   to all of them.
 */
@Composable
internal fun PropertyValueField(
    property: PropertyDefinition,
    value: JsonElement?,
    onChange: (ActorValueChanges.PropertyValue) -> Unit,
    modifier: Modifier = Modifier,
    label: String = property.name,
    choices: ReferenceChoices = ReferenceChoices(),
    isMixed: Boolean = false,
) {
    val mixed = if (isMixed) stringResource(Res.string.scene_inspector_mixed) else null
    // For what has no room of its own to say so.
    val mixedLabel = if (isMixed) stringResource(Res.string.scene_inspector_mixed_value, label) else label
    when (val saved = property.startingWith(value)) {
        is PropertyDefinition.Number -> NumberField(
            modifier = modifier.fillMaxWidth(),
            label = label,
            value = saved.initialValue.takeUnless { isMixed },
            onValueChange = { onChange(ActorValueChanges.PropertyValue(property.name, number = it)) },
            placeholder = mixed,
        )
        is PropertyDefinition.Text -> BufferedTextField(
            modifier = modifier.fillMaxWidth(),
            value = if (isMixed) "" else saved.initialValue,
            onValueChange = { onChange(ActorValueChanges.PropertyValue(property.name, text = it)) },
            label = label,
            placeholder = mixed,
        )
        is PropertyDefinition.Toggle -> LabeledSwitch(
            modifier = modifier.fillMaxWidth().padding(start = 4.dp),
            label = mixedLabel,
            checked = saved.initialValue && !isMixed,
            onCheckedChange = { onChange(ActorValueChanges.PropertyValue(property.name, toggle = it)) },
            labelStyle = MaterialTheme.typography.bodyMedium,
        )
        is PropertyDefinition.Color -> ColorField(
            modifier = modifier.fillMaxWidth(),
            color = saved.initialValue.takeUnless { isMixed },
            onColorChange = { onChange(ActorValueChanges.PropertyValue(property.name, color = it)) },
            label = label,
            placeholder = mixed,
        )
        is PropertyDefinition.ActorType -> Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text = label, style = MaterialTheme.typography.bodyMedium)
            ActorTypeChoice(
                actorType = if (isMixed) "" else saved.initialValue,
                actorTypeNames = choices.actorTypeNames,
                onSelected = { onChange(ActorValueChanges.PropertyValue(property.name, actorType = it)) },
                isNoneOffered = true,
                mixedLabel = mixed,
            )
        }
        is PropertyDefinition.AudioFile -> AudioPropertyField(
            property = saved,
            label = label,
            mixedLabel = mixed,
            audioFiles = choices.audioFiles,
            onChange = onChange,
            modifier = modifier,
        )
        is PropertyDefinition.NumberList -> NumberListField(
            modifier = modifier,
            label = mixedLabel,
            items = if (isMixed) emptyList() else saved.initialValue,
            onItemsChange = { onChange(ActorValueChanges.PropertyValue(property.name, numberList = it)) },
        )
        is PropertyDefinition.TextList -> TextListField(
            modifier = modifier,
            label = mixedLabel,
            items = if (isMixed) emptyList() else saved.initialValue,
            onItemsChange = { onChange(ActorValueChanges.PropertyValue(property.name, textList = it)) },
        )
        // Only a parameter can be a Scene, a key, or an Actor, never a Property a Scene keeps.
        is PropertyDefinition.Scene, is PropertyDefinition.Key, is PropertyDefinition.Actor, is PropertyDefinition.Place -> Unit
    }
}

@Composable
private fun AudioPropertyField(
    property: PropertyDefinition.AudioFile,
    label: String,
    mixedLabel: String?,
    audioFiles: AudioFiles?,
    onChange: (ActorValueChanges.PropertyValue) -> Unit,
    modifier: Modifier = Modifier,
) = Row(
    modifier = modifier.fillMaxWidth(),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val isMusic = property is PropertyDefinition.Music
    Text(text = label, style = MaterialTheme.typography.bodyMedium)
    AudioFileChoice(
        path = if (mixedLabel == null) property.initialValue else "",
        paths = if (isMusic) audioFiles?.music else audioFiles?.sounds,
        placeholder = if (isMusic) Res.string.block_music_choose else Res.string.block_sound_choose,
        noneYet = if (isMusic) Res.string.audio_music_none_yet else Res.string.audio_sounds_none_yet,
        canChooseNone = true,
        mixedLabel = mixedLabel,
        onSelected = { onChange(if (isMusic) ActorValueChanges.PropertyValue(property.name, music = it) else ActorValueChanges.PropertyValue(property.name, sound = it)) },
    )
}
