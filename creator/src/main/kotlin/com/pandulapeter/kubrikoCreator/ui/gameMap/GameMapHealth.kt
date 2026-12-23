/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.gameMap

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.context.HealthFinding
import com.pandulapeter.kubrikoCreator.ui.HealthFindingPlace
import com.pandulapeter.kubrikoCreator.ui.HealthFindingRow
import com.pandulapeter.kubrikoCreator.ui.HealthSeverityIcon
import com.pandulapeter.kubrikoCreator.ui.components.AccentIcon
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.game_map_problems
import kubriko.creator.generated.resources.game_map_show_all
import kubriko.creator.generated.resources.game_map_worth_a_look
import kubriko.creator.generated.resources.health_hints_fewer
import kubriko.creator.generated.resources.health_hints_more
import org.jetbrains.compose.resources.stringResource

/**
 * What the map says of the game's health in [groups], all of them problems or all of them hints ([isProblem]), each under
 * what it is about: every problem, and the first few hints with the way to the rest ([expansion]).
 */
internal fun LazyGridScope.healthSection(
    groups: List<HealthGroup>,
    isProblem: Boolean,
    expansion: HealthSectionExpansion,
    onFindingSelected: (HealthFinding) -> Unit,
    onOwnerSelected: (HealthFindingPlace) -> Unit,
) {
    if (groups.isEmpty()) return
    val sectionKey = if (isProblem) "problems" else "hints"
    fullWidthItem(key = sectionKey) { HealthSectionTitle(isProblem, count = groups.sumOf { it.findings.size }) }
    (if (isProblem || expansion.isShowingAllHints) groups else groups.take(MAXIMUM_COLLAPSED_GROUPS)).forEach { group ->
        // A name can be anything, a path too, so what a key is for comes before it.
        val groupKey = "$sectionKey/${group.kind}/${group.name}"
        val isExpandable = group.findings.size > MAXIMUM_WHOLE_GROUP
        val shown = if (isExpandable && !expansion.isExpanded(groupKey)) group.findings.take(MAXIMUM_COLLAPSED_FINDINGS) else group.findings
        fullWidthItem(key = "title/$groupKey") { HealthGroupTitle(group, onOwnerSelected) }
        items(count = shown.size, key = { "finding/$it/$groupKey" }, span = { GridItemSpan(maxLineSpan) }) { index ->
            val finding = shown[index]
            HealthFindingRow(
                modifier = Modifier.padding(start = FINDING_INDENT).clip(MaterialTheme.shapes.small),
                finding = finding,
                onOpen = if (group.owner == null) null else ({ onFindingSelected(finding) }),
            )
        }
        if (isExpandable) {
            fullWidthItem(key = "more/$groupKey") {
                ShowMoreButton(
                    modifier = Modifier.padding(start = FINDING_INDENT),
                    text = if (expansion.isExpanded(groupKey)) stringResource(Res.string.health_hints_fewer) else stringResource(Res.string.health_hints_more, group.findings.size - shown.size),
                    onClick = { expansion.toggle(groupKey) },
                )
            }
        }
    }
    if (!isProblem && groups.size > MAXIMUM_COLLAPSED_GROUPS) {
        fullWidthItem(key = "$sectionKey/all") {
            ShowMoreButton(
                text = if (expansion.isShowingAllHints) stringResource(Res.string.health_hints_fewer) else stringResource(Res.string.game_map_show_all, groups.size),
                onClick = { expansion.isShowingAllHints = !expansion.isShowingAllHints },
            )
        }
    }
}

@Composable
private fun HealthSectionTitle(
    isProblem: Boolean,
    count: Int,
) = Row(
    modifier = Modifier.padding(horizontal = 8.dp).padding(top = 10.dp, bottom = 2.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    HealthSeverityIcon(isProblem)
    Text(
        text = stringResource(if (isProblem) Res.string.game_map_problems else Res.string.game_map_worth_a_look),
        style = MaterialTheme.typography.titleSmall,
    )
    Count(count)
}

/**
 * What the findings under it are about, which it opens.
 */
@Composable
private fun HealthGroupTitle(
    group: HealthGroup,
    onOwnerSelected: (HealthFindingPlace) -> Unit,
) = Row(
    modifier = group.owner?.let { Modifier.gameMapRow { onOwnerSelected(it) } } ?: Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    AccentIcon(
        icon = group.kind.icon,
        accent = group.kind.accent,
        size = 20.dp,
    )
    Text(
        modifier = Modifier.weight(1f, fill = false),
        text = group.findings.first().ownerText(),
        style = MaterialTheme.typography.titleSmall,
    )
    if (group.findings.size > 1) Count(group.findings.size)
}

@Composable
private fun Count(count: Int) = Text(
    text = "$count",
    style = MaterialTheme.typography.labelMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
)

@Composable
private fun ShowMoreButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) = Row(modifier) {
    TextButton(
        modifier = Modifier.heightIn(max = 28.dp),
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
        onClick = onClick,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}

/**
 * How many parts of the game with a hint are listed before the rest is asked for.
 */
private const val MAXIMUM_COLLAPSED_GROUPS = 6

/**
 * How many findings of one part are listed at once. A group of one more than [MAXIMUM_COLLAPSED_FINDINGS] is listed whole,
 * since the button would take the room of the one it hides.
 */
private const val MAXIMUM_WHOLE_GROUP = 4
private const val MAXIMUM_COLLAPSED_FINDINGS = 3
private val FINDING_INDENT = 22.dp
