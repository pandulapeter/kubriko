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
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.console.ConsoleLines
import com.pandulapeter.kubrikoCreator.ui.components.IconActionButton
import com.pandulapeter.kubrikoCreator.ui.theme.CreatorMotion
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.action_ask_to_fix_it
import kubriko.creator.generated.resources.action_ask_to_fix_them
import kubriko.creator.generated.resources.action_show_first_problem
import kubriko.creator.generated.resources.console_problem_starting
import kubriko.creator.generated.resources.console_problems_summary
import kubriko.creator.generated.resources.ic_ai
import kubriko.creator.generated.resources.ic_search
import kubriko.creator.generated.resources.ic_warning
import org.jetbrains.compose.resources.DrawableResource
import org.jetbrains.compose.resources.StringResource
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * How many problems the last build has, pinned above the [lines] that say them until the next build starts.
 *
 * @param onShowFirst Goes to the first of them, offered while its line is still there.
 * @param onAskToFix Hands them to the assistant, or null while there is none.
 */
@Composable
internal fun ConsoleProblemSummary(
    lines: ConsoleLines,
    onShowFirst: () -> Unit,
    onAskToFix: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    val problems = rememberLast(lines.takeIf { it.problemCount > 0 })
    AnimatedVisibility(
        modifier = modifier,
        visible = lines.problemCount > 0,
        enter = expandVertically(CreatorMotion.medium()) + fadeIn(CreatorMotion.medium()),
        exit = shrinkVertically(CreatorMotion.medium()) + fadeOut(CreatorMotion.short()),
    ) {
        if (problems != null) {
            BoxWithConstraints(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceContainer)) {
                val isCompact = maxWidth < COMPACT_SUMMARY_WIDTH
                Row(
                    modifier = Modifier.height(32.dp).padding(start = 12.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        modifier = Modifier.size(14.dp),
                        painter = painterResource(Res.drawable.ic_warning),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                    Text(
                        modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                        text = problemsText(problems),
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (problems.firstProblem != null) {
                        SummaryAction(Res.drawable.ic_search, Res.string.action_show_first_problem, isCompact, onShowFirst)
                    }
                    if (onAskToFix != null) {
                        SummaryAction(Res.drawable.ic_ai, if (problems.problemCount == 1) Res.string.action_ask_to_fix_it else Res.string.action_ask_to_fix_them, isCompact, onAskToFix)
                    }
                }
            }
        }
    }
}

/**
 * Something the summary offers, named in words, or only by its tooltip when [isCompact].
 */
@Composable
private fun SummaryAction(
    icon: DrawableResource,
    label: StringResource,
    isCompact: Boolean,
    onClick: () -> Unit,
) = if (isCompact) {
    IconActionButton(
        icon = icon,
        label = label,
        onClick = onClick,
    )
} else {
    TextButton(
        modifier = Modifier.height(28.dp),
        contentPadding = PaddingValues(horizontal = 8.dp),
        onClick = onClick,
    ) {
        Text(text = stringResource(label), style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

/**
 * How many problems [lines] have since the last build started: a game that didn't start has only that one, which no build
 * reported.
 */
@Composable
internal fun problemsText(lines: ConsoleLines): String = if (lines.problemCount == 1 && lines.latestProblem is ConsoleEntry.SessionFailure) {
    stringResource(Res.string.console_problem_starting)
} else {
    pluralStringResource(Res.plurals.console_problems_summary, lines.problemCount, lines.problemCount)
}

/**
 * Under how wide a console its summary names what it offers with icons only.
 */
private val COMPACT_SUMMARY_WIDTH = 420.dp
