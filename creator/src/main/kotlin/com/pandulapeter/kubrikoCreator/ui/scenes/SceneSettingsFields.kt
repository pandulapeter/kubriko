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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.commands.scenes.SetSceneSettings
import com.pandulapeter.kubrikoCreator.scenes.SceneSettingsState
import com.pandulapeter.kubrikoCreator.ui.actorTypes.AudioFileChoice
import com.pandulapeter.kubrikoCreator.ui.components.ColorField
import com.pandulapeter.kubrikoCreator.ui.components.LabeledSwitch
import com.pandulapeter.kubrikoCreator.ui.components.NumberField
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.actor_type_height
import kubriko.creator.generated.resources.actor_type_width
import kubriko.creator.generated.resources.audio_music_none_yet
import kubriko.creator.generated.resources.scene_settings_background_and_music
import kubriko.creator.generated.resources.scene_settings_bounds
import kubriko.creator.generated.resources.scene_settings_camera
import kubriko.creator.generated.resources.scene_settings_camera_x
import kubriko.creator.generated.resources.scene_settings_camera_y
import kubriko.creator.generated.resources.scene_settings_center_x
import kubriko.creator.generated.resources.scene_settings_center_y
import kubriko.creator.generated.resources.scene_settings_fits_view
import kubriko.creator.generated.resources.scene_settings_music
import kubriko.creator.generated.resources.scene_settings_music_none
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * A Scene's settings, each group under a title of its own: its bounds, where the camera starts (or whether the game's view
 * fits the bounds), and its background color and music.
 *
 * @param music The music files the project has, by their path from `composeResources`, or null while they aren't known.
 * @param onChange Called with the values to change, as `set_scene_settings` takes them (without the Scene).
 */
@Composable
internal fun SceneSettingsFields(
    values: SceneSettingsState.Values,
    music: List<String>?,
    onChange: (SetSceneSettings.Input.() -> SetSceneSettings.Input) -> Unit,
    modifier: Modifier = Modifier,
) = Column(
    modifier = modifier,
    verticalArrangement = Arrangement.spacedBy(8.dp),
) {
    SectionTitle(Res.string.scene_settings_bounds)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumberField(modifier = Modifier.weight(1f), label = Res.string.scene_settings_center_x, value = values.x, onValueChange = { onChange { copy(x = it) } })
        NumberField(modifier = Modifier.weight(1f), label = Res.string.scene_settings_center_y, value = values.y, onValueChange = { onChange { copy(y = it) } })
    }
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        NumberField(modifier = Modifier.weight(1f), label = Res.string.actor_type_width, value = values.width, onValueChange = { onChange { copy(width = it) } }, isValid = { it > 0f })
        NumberField(modifier = Modifier.weight(1f), label = Res.string.actor_type_height, value = values.height, onValueChange = { onChange { copy(height = it) } }, isValid = { it > 0f })
    }
    SectionTitle(Res.string.scene_settings_camera)
    LabeledSwitch(
        modifier = Modifier.fillMaxWidth(),
        label = stringResource(Res.string.scene_settings_fits_view),
        checked = values.fitsView,
        onCheckedChange = { onChange { copy(fitsView = it) } },
    )
    // A Scene fitting the view centers the camera on its bounds, so where the camera starts doesn't matter then.
    AnimatedVisibility(visible = !values.fitsView) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            NumberField(modifier = Modifier.weight(1f), label = Res.string.scene_settings_camera_x, value = values.cameraX, onValueChange = { onChange { copy(cameraX = it) } })
            NumberField(modifier = Modifier.weight(1f), label = Res.string.scene_settings_camera_y, value = values.cameraY, onValueChange = { onChange { copy(cameraY = it) } })
        }
    }
    SectionTitle(Res.string.scene_settings_background_and_music)
    ColorField(
        color = values.backgroundColor,
        onColorChange = { onChange { copy(backgroundColor = it) } },
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Text(
            text = stringResource(Res.string.scene_settings_music),
            style = MaterialTheme.typography.labelMedium,
        )
        AudioFileChoice(
            path = values.music,
            paths = music,
            placeholder = Res.string.scene_settings_music_none,
            noneYet = Res.string.audio_music_none_yet,
            onSelected = { path -> onChange { copy(music = path) } },
            canChooseNone = true,
        )
    }
}

@Composable
private fun SectionTitle(title: StringResource) = Text(
    text = stringResource(title),
    style = MaterialTheme.typography.labelMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)
