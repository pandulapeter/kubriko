/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_review_opt_in
import kubriko.creator.generated.resources.project_settings_creator_play
import kubriko.creator.generated.resources.project_settings_creator_play_description
import kubriko.creator.generated.resources.project_settings_creator_scenes
import kubriko.creator.generated.resources.project_settings_creator_scenes_description
import kubriko.creator.generated.resources.project_settings_creator_types
import kubriko.creator.generated.resources.project_settings_creator_types_description
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.stringResource

/**
 * What works in a project made without Kubriko Creator, from what every game has to what this one needs a change for, which
 * [onReviewOptIn] shows.
 */
@Composable
internal fun CreatorLevelsPage(onReviewOptIn: () -> Unit) = Column(
    verticalArrangement = Arrangement.spacedBy(16.dp),
) {
    Level(Res.string.project_settings_creator_play, Res.string.project_settings_creator_play_description)
    Level(Res.string.project_settings_creator_scenes, Res.string.project_settings_creator_scenes_description)
    Level(Res.string.project_settings_creator_types, Res.string.project_settings_creator_types_description)
    Button(onClick = onReviewOptIn) {
        Text(stringResource(Res.string.action_review_opt_in))
    }
}

@Composable
private fun Level(
    title: StringResource,
    description: StringResource,
) = Column(
    verticalArrangement = Arrangement.spacedBy(2.dp),
) {
    Text(
        text = stringResource(title),
        style = MaterialTheme.typography.titleSmall,
    )
    Text(
        text = stringResource(description),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}
