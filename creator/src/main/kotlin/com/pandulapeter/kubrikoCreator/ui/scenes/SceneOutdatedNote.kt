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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.components.WithTooltip
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_reload_scene
import kubriko.creator.generated.resources.scene_outdated
import kubriko.creator.generated.resources.scene_waiting_for_approval
import org.jetbrains.compose.resources.stringResource

/**
 * Says that the Scene shows older classes than its sources, cut short with an ellipsis (whole in its tooltip), with
 * Reload: because a build failed, or because changed code waits for the user to allow it to run
 * ([isWaitingForApproval]), which Reload does. While an agent works even the user's own changes wait, so it doesn't say
 * whose they are.
 */
@Composable
internal fun SceneOutdatedNote(
    isWaitingForApproval: Boolean,
    onReload: () -> Unit,
    modifier: Modifier = Modifier,
) = Row(
    modifier = modifier,
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    val note = stringResource(if (isWaitingForApproval) Res.string.scene_waiting_for_approval else Res.string.scene_outdated)
    WithTooltip(label = note, modifier = Modifier.weight(1f, fill = false)) {
        Text(
            text = note,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.tertiary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
    TextButton(onClick = onReload) {
        Text(stringResource(Res.string.action_reload_scene), maxLines = 1)
    }
}
