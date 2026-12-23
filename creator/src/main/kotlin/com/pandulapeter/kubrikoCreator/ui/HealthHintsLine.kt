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

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.ui.components.WithTooltip
import com.pandulapeter.kubrikoCreator.ui.components.rememberMenuAnchor
import com.pandulapeter.kubrikoCreator.ui.components.rememberRightClickMenuState
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.health_hints_count
import kubriko.creator.generated.resources.health_hints_open
import kubriko.creator.generated.resources.health_problems_count
import kubriko.creator.generated.resources.ic_chevron
import org.jetbrains.compose.resources.painterResource
import org.jetbrains.compose.resources.pluralStringResource
import org.jetbrains.compose.resources.stringResource

/**
 * One line counting the problems and hints of an editor's subject, which opens them ([HealthHintsPopover]). Where there is
 * no room for the words, it keeps the numbers and says the words in its tooltip, and to a screen reader.
 *
 * @param onOpen Goes to where a finding is.
 */
@Composable
internal fun HealthHintsLine(
    summary: HealthSummary,
    onOpen: (HealthFinding) -> Unit,
    modifier: Modifier = Modifier,
) {
    val menu = rememberRightClickMenuState()
    val anchor = rememberMenuAnchor(menu)
    val roomForWords = with(LocalDensity.current) { ROOM_FOR_WORDS.roundToPx() }
    var isShort by remember { mutableStateOf(false) }
    val hint = stringResource(Res.string.health_hints_open)
    Box(
        modifier = modifier.fillMaxWidth().onSizeChanged { isShort = it.width < roomForWords },
    ) {
        WithTooltip(label = if (isShort) summary.countsText() else hint) {
            Row(
                modifier = anchor.modifier
                    .offset(x = -LINE_PADDING)
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClickLabel = hint, role = Role.Button, onClick = anchor::open)
                    .height(24.dp)
                    .padding(horizontal = LINE_PADDING),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val problems = summary.problems.size
                val hints = summary.hints.size
                if (problems > 0) {
                    CountOf(
                        isProblem = true,
                        count = problems,
                        words = pluralStringResource(Res.plurals.health_problems_count, problems, problems),
                        isShort = isShort,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                if (hints > 0) {
                    CountOf(
                        isProblem = false,
                        count = hints,
                        words = pluralStringResource(Res.plurals.health_hints_count, hints, hints),
                        isShort = isShort,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    modifier = Modifier.size(12.dp),
                    painter = painterResource(Res.drawable.ic_chevron),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        HealthHintsPopover(menu, summary, onOpen)
    }
}

@Composable
private fun CountOf(
    isProblem: Boolean,
    count: Int,
    words: String,
    isShort: Boolean,
    color: Color,
) = Row(
    horizontalArrangement = Arrangement.spacedBy(4.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    HealthSeverityIcon(isProblem)
    Text(
        modifier = if (isShort) Modifier.clearAndSetSemantics { contentDescription = words } else Modifier,
        text = if (isShort) "$count" else words,
        style = MaterialTheme.typography.labelMedium,
        color = color,
        maxLines = 1,
        softWrap = false,
    )
}

/**
 * How wide the line's room has to be for its words, which `10 problems` beside `10 hints` need.
 */
private val ROOM_FOR_WORDS = 160.dp

/**
 * The line's own padding, which it is moved back by, so that its first icon lines up with the title above it.
 */
private val LINE_PADDING = 6.dp
