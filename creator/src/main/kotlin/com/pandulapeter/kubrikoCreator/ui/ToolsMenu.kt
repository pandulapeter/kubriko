/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.gradle.EntryPoint
import com.pandulapeter.kubrikoCreator.ui.components.ContextAction
import com.pandulapeter.kubrikoCreator.ui.components.RightClickMenu
import com.pandulapeter.kubrikoCreator.ui.components.WithTooltip
import com.pandulapeter.kubrikoCreator.ui.components.rememberMenuAnchor
import com.pandulapeter.kubrikoCreator.ui.components.rememberRightClickMenuState
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_run_tool
import kubriko.creator.generated.resources.action_stop_tool
import kubriko.creator.generated.resources.ic_chevron
import kubriko.creator.generated.resources.ic_open_in_new
import kubriko.creator.generated.resources.ic_play
import kubriko.creator.generated.resources.ic_stop
import kubriko.creator.generated.resources.tools_menu
import kubriko.creator.generated.resources.tools_menu_description
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The project's own [tools] (its level editor beside the game), each run from here or, while it is among the [running] ones,
 * stopped, which one that is no longer a tool can be too. The menu's icon is tinted while any runs.
 */
@Composable
internal fun ToolsMenu(
    tools: List<EntryPoint>,
    running: List<EntryPoint>,
    onRun: (EntryPoint) -> Unit,
    onStop: (EntryPoint) -> Unit,
) = Box {
    val menu = rememberRightClickMenuState()
    val anchor = rememberMenuAnchor(menu)
    WithTooltip(stringResource(Res.string.tools_menu_description)) {
        TextButton(
            modifier = anchor.modifier.height(32.dp),
            contentPadding = PaddingValues(start = 8.dp, end = 4.dp),
            onClick = anchor::open,
        ) {
            Icon(
                modifier = Modifier.size(16.dp),
                painter = painterResource(Res.drawable.ic_open_in_new),
                contentDescription = null,
                tint = if (running.isNotEmpty()) MaterialTheme.colorScheme.tertiary else LocalContentColor.current,
            )
            Text(modifier = Modifier.padding(start = 6.dp), text = stringResource(Res.string.tools_menu))
            Icon(modifier = Modifier.size(16.dp), painter = painterResource(Res.drawable.ic_chevron), contentDescription = null)
        }
    }
    RightClickMenu(
        state = menu,
        actions = (tools + running).distinctBy { it.id }.map { tool ->
            val isRunning = running.any { it.id == tool.id }
            ContextAction(
                label = stringResource(if (isRunning) Res.string.action_stop_tool else Res.string.action_run_tool, gradleModuleName(tool.modulePath)),
                icon = if (isRunning) Res.drawable.ic_stop else Res.drawable.ic_play,
                identity = tool.id,
            ) { if (isRunning) onStop(tool) else onRun(tool) }
        },
    )
}
