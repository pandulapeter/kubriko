/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.code

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.WithTooltip
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_open_in_system_editor
import kubriko.creator.generated.resources.code_close_tab
import kubriko.creator.generated.resources.code_problem_count
import kubriko.creator.generated.resources.code_unsaved
import kubriko.creator.generated.resources.ic_close
import kubriko.creator.generated.resources.ic_code
import kubriko.creator.generated.resources.ic_open_in_new
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * The open files ([tabs]) above the code of the one at [shownPath], each named by as much of its path as tells it apart, with a mark
 * for changes not saved yet, and what opens the shown one in the system's editor.
 *
 * @param problemCountOf How many problems the last build found in a file.
 */
@Composable
internal fun CodeTabStrip(
    tabs: CodeTabs,
    shownPath: String,
    problemCountOf: (path: String) -> Int,
    onSelect: (path: String) -> Unit,
    onClose: (path: String) -> Unit,
    onOpenOutside: () -> Unit,
) = Row(
    modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainerLow),
    verticalAlignment = Alignment.CenterVertically,
) {
    val names = remember(tabs.paths.toList()) { shortNamesOf(tabs.paths) }
    Row(
        modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
    ) {
        tabs.paths.forEach { path ->
            key(path) {
                CodeTab(
                    name = names.getValue(path),
                    path = path,
                    isShown = path == shownPath,
                    hasUnsavedText = tabs.stateOf(path)?.hasUnsavedText == true,
                    problemCount = problemCountOf(path),
                    onSelect = { onSelect(path) },
                    onClose = { onClose(path) },
                )
            }
        }
    }
    IconActionButton(icon = Res.drawable.ic_open_in_new, label = Res.string.action_open_in_system_editor, onClick = onOpenOutside)
}

@Composable
private fun CodeTab(
    name: String,
    path: String,
    isShown: Boolean,
    hasUnsavedText: Boolean,
    problemCount: Int,
    onSelect: () -> Unit,
    onClose: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val requester = remember { BringIntoViewRequester() }
    LaunchedEffect(isShown) { if (isShown) requester.bringIntoView() }
    WithTooltip(label = listOfNotNull(path, stringResource(Res.string.code_unsaved).takeIf { hasUnsavedText }, if (problemCount > 0) pluralStringResource(Res.plurals.code_problem_count, problemCount, problemCount) else null).joinToString("\n")) {
        Row(
            modifier = Modifier
                .bringIntoViewRequester(requester)
                .height(36.dp)
                .background(if (isShown) colors.surface else colors.surfaceContainerLow)
                .clickable(role = Role.Tab, onClick = onSelect)
                .semantics { selected = isShown }
                .padding(start = 12.dp, end = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(modifier = Modifier.size(16.dp), painter = painterResource(Res.drawable.ic_code), contentDescription = null, tint = Accent.CODE.color)
            Text(
                text = name,
                style = MaterialTheme.typography.labelLarge,
                color = when {
                    problemCount > 0 -> colors.error
                    isShown -> colors.onSurface
                    else -> colors.onSurfaceVariant
                },
                maxLines = 1,
            )
            Box(Modifier.size(6.dp).background(if (hasUnsavedText) colors.primary else colors.surface.copy(alpha = 0f), CircleShape))
            IconActionButton(icon = Res.drawable.ic_close, label = stringResource(Res.string.code_close_tab, name), onClick = onClose, isSmall = true, isFocusable = false)
        }
    }
}

/**
 * What each of [paths] is called among the others: its file's name, after as many of its folders as another of that name takes to
 * be told apart.
 */
internal fun shortNamesOf(paths: List<String>): Map<String, String> = paths.associateWith { path ->
    val segments = path.split('/')
    (1..segments.size).map { count -> segments.takeLast(count).joinToString("/") }
        .firstOrNull { name -> paths.none { it != path && (it == name || it.endsWith("/$name")) } } ?: path
}
