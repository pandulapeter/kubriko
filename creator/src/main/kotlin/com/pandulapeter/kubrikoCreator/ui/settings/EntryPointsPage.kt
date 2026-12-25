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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.ui.entryPointName
import com.pandulapeter.kubrikoCreator.ui.kindText
import com.pandulapeter.kubrikoCreator.ui.playedOn
import com.pandulapeter.kubrikoCreator.workspace.EntryPoints
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_entry_point_is_game
import kubriko.creator.generated.resources.action_entry_point_is_tool
import kubriko.creator.generated.resources.action_make_default_entry_point
import kubriko.creator.generated.resources.entry_point_chosen_here
import kubriko.creator.generated.resources.entry_point_default
import kubriko.creator.generated.resources.entry_point_with_arguments
import kubriko.creator.generated.resources.project_settings_entry_points_game
import kubriko.creator.generated.resources.project_settings_entry_points_tools
import org.jetbrains.compose.resources.stringResource

/**
 * What the project can start on each platform, the game's before its tools: which one of several of a platform everyone plays
 * ([onDefaultChosen]), and which of the desktop ones are tools ([onRoleChosen], given whether it is one).
 */
@Composable
internal fun EntryPointsPage(
    entryPoints: EntryPoints,
    onDefaultChosen: (EntryPoint) -> Unit,
    onRoleChosen: (EntryPoint, Boolean) -> Unit,
) = Column(
    verticalArrangement = Arrangement.spacedBy(4.dp),
) {
    val tools = entryPoints.available.filter { it.isTool }
    val games = entryPoints.available - tools.toSet()
    if (tools.isNotEmpty() && games.isNotEmpty()) GroupTitle(stringResource(Res.string.project_settings_entry_points_game))
    games.forEach { entryPoint ->
        EntryPointRow(
            entryPoint = entryPoint,
            entryPoints = entryPoints,
            onDefaultChosen = onDefaultChosen,
            onRoleChosen = onRoleChosen,
        )
    }
    if (tools.isNotEmpty()) GroupTitle(stringResource(Res.string.project_settings_entry_points_tools))
    tools.forEach { entryPoint ->
        EntryPointRow(
            entryPoint = entryPoint,
            entryPoints = entryPoints,
            onDefaultChosen = onDefaultChosen,
            onRoleChosen = onRoleChosen,
        )
    }
}

@Composable
private fun GroupTitle(text: String) = Text(
    modifier = Modifier.padding(top = 8.dp),
    text = text,
    style = MaterialTheme.typography.labelMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun EntryPointRow(
    entryPoint: EntryPoint,
    entryPoints: EntryPoints,
    onDefaultChosen: (EntryPoint) -> Unit,
    onRoleChosen: (EntryPoint, Boolean) -> Unit,
) {
    val ofKind = entryPoints.available.filter { it.kind == entryPoint.kind }
    val isDefault = entryPoints.defaults[entryPoint.kind]?.id == entryPoint.id
    val platform = kindText(entryPoint.kind.playedOn)
    val start = entryPoint.setup?.let { stringResource(Res.string.entry_point_with_arguments, platform, it.gradleArguments.joinToString(" ")) } ?: platform
    SettingsRow(
        label = entryPointName(entryPoint, ofKind),
        description = if (!isDefault && entryPoints.chosen[entryPoint.kind]?.id == entryPoint.id) stringResource(Res.string.entry_point_chosen_here, start) else start,
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (entryPoint.kind == EntryPoint.Kind.DESKTOP && ofKind.size > 1) {
                TextButton(onClick = { onRoleChosen(entryPoint, !entryPoint.isTool) }) {
                    Text(stringResource(if (entryPoint.isTool) Res.string.action_entry_point_is_game else Res.string.action_entry_point_is_tool))
                }
            }
            when {
                isDefault && ofKind.size > 1 -> Text(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    text = stringResource(Res.string.entry_point_default),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                !isDefault && !entryPoint.isTool -> TextButton(onClick = { onDefaultChosen(entryPoint) }) {
                    Text(stringResource(Res.string.action_make_default_entry_point))
                }
            }
        }
    }
}
