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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.layout.layoutId
import androidx.compose.ui.unit.dp

/**
 * Whether the [ToolbarRoom.LABELED] children of the [ToolbarRow] have room for their labels.
 */
internal val LocalAreToolbarLabelsShown = compositionLocalOf { true }

/**
 * The toolbar's children beside each other, all of them within reach however narrow the window and long the names in them are.
 */
@Composable
internal fun ToolbarRow(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    var areLabelsShown by remember { mutableStateOf(true) }
    CompositionLocalProvider(LocalAreToolbarLabelsShown provides areLabelsShown) {
        ToolbarLayout(modifier, onLabelsShownChange = { areLabelsShown = it }, content)
    }
}

@Composable
private fun ToolbarLayout(
    modifier: Modifier,
    onLabelsShownChange: (Boolean) -> Unit,
    content: @Composable () -> Unit,
) = Layout(
    modifier = modifier,
    content = content,
) { measurables, constraints ->
    val natural = measurables.map { it.room to it.maxIntrinsicWidth(constraints.maxHeight) }
    // What the others leave takes the place of the space after it too, so that nothing left takes no room.
    val spaces = measurables.size - 1 - measurables.count { it.room == ToolbarRoom.REST }
    val isTight = natural.filter { it.first != ToolbarRoom.REST }.sumOf { it.second } + spaces * SPACING.roundToPx() > constraints.maxWidth
    val spacing = (if (isTight) TIGHT_SPACING else SPACING).roundToPx()
    val loose = constraints.copy(minWidth = 0, minHeight = 0)
    val available = constraints.maxWidth - spacing * spaces
    val shortestName = SHORTEST_NAME.roundToPx()
    val widths = toolbarWidths(natural, available, shortestName, iconOnly = ICON_ONLY.roundToPx())
    onLabelsShownChange(haveLabelsRoom(natural, available, shortestName))
    val placeables = measurables.mapIndexed { index, measurable ->
        val width = widths[index]
        measurable.measure(
            when (measurable.room) {
                null -> loose
                ToolbarRoom.REST -> (width - spacing).coerceAtLeast(0).let { constraints.copy(minWidth = it, maxWidth = it) }
                ToolbarRoom.NAME, ToolbarRoom.LABELED -> loose.copy(maxWidth = width)
            },
        )
    }
    layout(constraints.maxWidth, constraints.maxHeight) {
        var x = 0
        placeables.forEachIndexed { index, placeable ->
            placeable.placeRelative(x, Alignment.CenterVertically.align(placeable.height, constraints.maxHeight))
            x += if (measurables[index].room == ToolbarRoom.REST) widths[index] else placeable.width + spacing
        }
    }
}

private val Measurable.room get() = layoutId as? ToolbarRoom

private fun List<Pair<ToolbarRoom?, Int>>.widthOf(room: ToolbarRoom?) = filter { it.first == room }.sumOf { it.second }

/**
 * Whether the children fit into the [available] width with every label, the names cut to [shortestName] at most.
 */
private fun haveLabelsRoom(natural: List<Pair<ToolbarRoom?, Int>>, available: Int, shortestName: Int) =
    available - natural.widthOf(null) - natural.widthOf(ToolbarRoom.LABELED) >= natural.filter { it.first == ToolbarRoom.NAME }.sumOf { minOf(it.second, shortestName) }

/**
 * How wide each child is of the [available] width, given how each gives way and how wide it is by itself: a name keeps at least
 * [shortestName] while the labels show, and a labeled one without its label is [iconOnly].
 */
internal fun toolbarWidths(natural: List<Pair<ToolbarRoom?, Int>>, available: Int, shortestName: Int, iconOnly: Int): List<Int> {
    val names = natural.filter { it.first == ToolbarRoom.NAME }.map { it.second }
    val isLabeled = haveLabelsRoom(natural, available, shortestName)
    val labeled = natural.map { (room, width) -> if (room == ToolbarRoom.LABELED && !isLabeled) minOf(width, iconOnly) else width }
    val besideNames = available - natural.widthOf(null) - natural.indices.filter { natural[it].first == ToolbarRoom.LABELED }.sumOf { labeled[it] }
    val longestName = longestOf(names, besideNames)
    val rest = besideNames - names.sumOf { minOf(it, longestName) }
    return natural.mapIndexed { index, (room, width) ->
        when (room) {
            ToolbarRoom.REST -> rest.coerceAtLeast(0)
            ToolbarRoom.NAME -> minOf(width, longestName)
            ToolbarRoom.LABELED, null -> labeled[index]
        }
    }
}

/**
 * What the longest of [widths] are cut to for all of them to fit into [room], the shorter ones as they are.
 */
private fun longestOf(widths: List<Int>, room: Int): Int {
    var left = room.coerceAtLeast(0)
    widths.sorted().forEachIndexed { index, width ->
        val share = left / (widths.size - index)
        if (width > share) return share
        left -= width
    }
    return widths.maxOrNull() ?: 0
}

private val SPACING = 8.dp
private val TIGHT_SPACING = 4.dp

/**
 * How wide a button naming something is cut at most while the others keep their labels: its icons, and the start of the name.
 */
private val SHORTEST_NAME = 120.dp

/**
 * How wide a labeled button is with its icon alone.
 */
private val ICON_ONLY = 44.dp
