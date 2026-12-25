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

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.actors.StoryReading
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.console.ConsoleLines
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.components.PanelHeader
import com.pandulapeter.kubrikoCreator.ui.components.WithTooltip
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorMotion
import kotlinx.coroutines.flow.StateFlow
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_clear_console
import kubriko.creator.generated.resources.action_collapse_console
import kubriko.creator.generated.resources.action_copy_console
import kubriko.creator.generated.resources.action_expand_console
import kubriko.creator.generated.resources.action_show_first_problem
import kubriko.creator.generated.resources.console_title
import kubriko.creator.generated.resources.ic_clear
import kubriko.creator.generated.resources.ic_console
import kubriko.creator.generated.resources.ic_copy
import kubriko.creator.generated.resources.ic_move_up
import kubriko.creator.generated.resources.ic_warning
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.stringResource

/**
 * The console's title row, which stays when the console is collapsed, then saying the first problem of the last build and
 * how many there are, or else the newest of the [lines], and what can be done about it as a whole. Offering the changed code
 * to run ([onRunChangedCode]) is here rather than only on the line saying so, since that line scrolls away. A collapsed one also says
 * where the [story] of the game that plays is, if anything tells.
 *
 * @param onShowProblem Opens the console at the problem the header says.
 */
@Composable
internal fun ConsoleHeader(
    lines: ConsoleLines,
    isExpanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    onShowProblem: () -> Unit,
    onCopy: () -> Unit,
    onClear: () -> Unit,
    onRunChangedCode: (() -> Unit)?,
    story: StateFlow<StoryReading?>? = null,
) = BoxWithConstraints(
    modifier = Modifier.fillMaxWidth(),
) {
    val isCompact = maxWidth < COMPACT_HEADER_WIDTH
    val storyWidth = maxWidth * STORY_SHARE
    val hasLines = lines.entries.isNotEmpty()
    PanelHeader(
        icon = Res.drawable.ic_console,
        title = stringResource(Res.string.console_title),
    ) {
        AnimatedVisibility(
            modifier = Modifier.weight(1f),
            visible = !isExpanded,
            enter = fadeIn(CreatorMotion.medium()),
            exit = fadeOut(CreatorMotion.short()),
        ) {
            val problem = lines.firstProblem
            if (problem != null) {
                CollapsedProblem(problem, problemsText(lines), lines.problemCount, onShowProblem)
            } else {
                lines.entries.lastOrNull()?.let { CollapsedLine(it, Modifier.padding(horizontal = 8.dp)) }
            }
        }
        if (story != null) {
            AnimatedVisibility(
                visible = !isExpanded,
                enter = fadeIn(CreatorMotion.medium()),
                exit = fadeOut(CreatorMotion.short()),
            ) {
                CollapsedStory(story, onClick = { onExpandedChange(true) }, modifier = Modifier.widthIn(max = storyWidth))
            }
        }
        AnimatedVisibility(
            visible = onRunChangedCode != null,
            enter = fadeIn(CreatorMotion.medium()),
            exit = fadeOut(CreatorMotion.short()),
        ) {
            RunChangedCodeButton(
                isCompact = isCompact,
                onClick = onRunChangedCode ?: {},
            )
        }
        IconActionButton(
            icon = Res.drawable.ic_copy,
            label = Res.string.action_copy_console,
            onClick = onCopy,
            isEnabled = hasLines,
        )
        IconActionButton(
            icon = Res.drawable.ic_clear,
            label = Res.string.action_clear_console,
            onClick = onClear,
            isEnabled = hasLines,
        )
        val arrowRotation by animateFloatAsState(if (isExpanded) 180f else 0f, CreatorMotion.medium())
        IconActionButton(
            modifier = Modifier.graphicsLayer { rotationZ = arrowRotation },
            icon = Res.drawable.ic_move_up,
            label = if (isExpanded) Res.string.action_collapse_console else Res.string.action_expand_console,
            onClick = { onExpandedChange(!isExpanded) },
        )
    }
}

/**
 * The [problem] the last build has, with how many there are ([count], in words the [summary]), which a click goes to.
 */
@Composable
private fun CollapsedProblem(
    problem: ConsoleEntry.Failing,
    summary: String,
    count: Int,
    onClick: () -> Unit,
) = Row(
    modifier = Modifier
        .clip(RoundedCornerShape(6.dp))
        .clickable(onClickLabel = stringResource(Res.string.action_show_first_problem), role = Role.Button, onClick = onClick)
        .padding(horizontal = 8.dp, vertical = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    WithTooltip(label = summary) {
        Text(
            modifier = Modifier
                .clearAndSetSemantics { contentDescription = summary }
                .background(MaterialTheme.colorScheme.error, CircleShape)
                .padding(horizontal = 5.dp)
                .widthIn(min = 6.dp),
            text = count.toString(),
            color = MaterialTheme.colorScheme.onError,
            style = MaterialTheme.typography.labelSmall,
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
    Icon(
        modifier = Modifier.size(14.dp),
        painter = painterResource(Res.drawable.ic_warning),
        contentDescription = null,
        tint = MaterialTheme.colorScheme.error,
    )
    CollapsedLine(problem)
}

@Composable
private fun CollapsedLine(
    entry: ConsoleEntry,
    modifier: Modifier = Modifier,
) = Text(
    modifier = modifier,
    text = entry.text(),
    color = entry.color(),
    style = MaterialTheme.typography.bodySmall,
    fontFamily = FontFamily.Monospace,
    maxLines = 1,
    overflow = TextOverflow.Ellipsis,
)

/**
 * Under how wide a console its header names what it offers with icons only.
 */
private val COMPACT_HEADER_WIDTH = 560.dp

/**
 * How much of the header's width where the story is may take.
 */
private const val STORY_SHARE = 0.35f
