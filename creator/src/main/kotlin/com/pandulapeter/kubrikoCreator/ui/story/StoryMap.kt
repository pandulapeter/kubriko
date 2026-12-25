/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.story

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.context.BeatWays
import com.pandulapeter.kubrikoCreator.ui.components.Accent
import com.pandulapeter.kubrikoCreator.ui.components.WithTooltip
import kotlinx.coroutines.launch
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.story_map_end
import kubriko.creator.generated.resources.story_map_not_reached
import org.jetbrains.compose.resources.stringResource

/**
 * The [beats] of a storyline as a graph with the ways between them ([storyMapLayoutOf]), those of the [selected] one lit
 * up, which it scrolls to. What is never reached is faded and dashed, and says so. The keys reach the same beats in the
 * outline, so the map is only pointed at.
 *
 * @param across Where it is scrolled to sideways.
 * @param down Where it is scrolled to from its top.
 */
@Composable
internal fun StoryMap(
    beats: List<BeatWays>,
    selected: Int?,
    onSelected: (Int) -> Unit,
    across: ScrollState,
    down: ScrollState,
    modifier: Modifier = Modifier,
) = BoxWithConstraints(modifier) {
    val layout = remember(beats) { storyMapLayoutOf(beats) }
    val density = LocalDensity.current.density
    val shown = selected?.let(layout.beats::getOrNull)
    LaunchedEffect(shown) {
        if (shown == null) return@LaunchedEffect
        // The map knows how much of it is visible only once it was laid out.
        withFrameNanos { }
        launch { down.animateScrollTo((shown.center.y * density).toInt() - down.viewportSize / 2) }
        across.animateScrollTo((shown.center.x * density).toInt() - across.viewportSize / 2)
    }
    Box(
        modifier = Modifier.fillMaxSize().verticalScroll(down).horizontalScroll(across).sizeIn(minWidth = maxWidth),
        contentAlignment = Alignment.TopCenter,
    ) {
        Box(Modifier.size(layout.size.width.dp, layout.size.height.dp)) {
            WaysBetweenBeats(layout, beats, selected)
            layout.beats.forEachIndexed { index, bounds ->
                BeatOnMap(
                    modifier = Modifier.placedAt(bounds),
                    beat = beats[index],
                    isSelected = index == selected,
                    onClick = { onSelected(index) },
                )
            }
            layout.end?.let { EndOnMap(Modifier.placedAt(it)) }
        }
    }
}

private fun Modifier.placedAt(bounds: Rect) = offset(bounds.left.dp, bounds.top.dp).size(bounds.width.dp, bounds.height.dp)

@Composable
private fun WaysBetweenBeats(layout: StoryMapLayout, beats: List<BeatWays>, selected: Int?) {
    val color = MaterialTheme.colorScheme.outline
    val litColor = Accent.EVENT.color
    val drawings = remember(layout) { layout.ways.map { StoryWayDrawing(linePathOf(it), arrowPathOf(it)) } }
    Canvas(Modifier.fillMaxSize()) {
        scale(density, pivot = Offset.Zero) {
            // The lit ones last, so that no other line crosses over them.
            layout.ways.forEachIndexed { index, way -> if (way.from != selected) drawWay(drawings[index], if (beats[way.from].isReached) color else color.copy(alpha = 0.5f), beats[way.from].isReached) }
            layout.ways.forEachIndexed { index, way -> if (way.from == selected) drawWay(drawings[index], litColor, beats[way.from].isReached) }
        }
    }
}

private class StoryWayDrawing(
    val line: Path,
    val arrow: Path,
)

private fun DrawScope.drawWay(drawing: StoryWayDrawing, color: Color, isReached: Boolean) {
    drawPath(drawing.line, color, style = Stroke(width = 1.5f, pathEffect = if (isReached) null else DASHES))
    drawPath(drawing.arrow, color)
}

/**
 * The curve through the points of [way], leaving and reaching each of them upright, and those of a loop sideways.
 */
private fun linePathOf(way: StoryMapWay) = Path().apply {
    moveTo(way.points.first().x, way.points.first().y)
    way.points.zipWithNext { from, to ->
        if (way.isLoop) {
            cubicTo(from.x + LOOP_WIDTH, from.y, to.x + LOOP_WIDTH, to.y, to.x, to.y)
        } else {
            val middle = (from.y + to.y) / 2
            cubicTo(from.x, middle, to.x, middle, to.x, to.y)
        }
    }
}

private fun arrowPathOf(way: StoryMapWay) = Path().apply {
    val tip = way.points.last()
    val before = way.points[way.points.lastIndex - 1]
    moveTo(tip.x, tip.y)
    if (way.isLoop) {
        lineTo(tip.x + ARROW_LENGTH, tip.y - ARROW_LENGTH / 2)
        lineTo(tip.x + ARROW_LENGTH, tip.y + ARROW_LENGTH / 2)
    } else {
        val back = if (tip.y > before.y) -ARROW_LENGTH else ARROW_LENGTH
        lineTo(tip.x - ARROW_LENGTH / 2, tip.y + back)
        lineTo(tip.x + ARROW_LENGTH / 2, tip.y + back)
    }
    close()
}

private val StoryMapWay.isLoop get() = from == to

@Composable
private fun BeatOnMap(
    beat: BeatWays,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) = Box(modifier) {
    val edge = if (isSelected) Accent.EVENT.color else MaterialTheme.colorScheme.outlineVariant
    WithTooltip(label = beat.name) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clip(SHAPE)
                .background(if (isSelected) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh)
                .drawBehind {
                    val width = (if (isSelected) 2.dp else 1.dp).toPx()
                    drawRoundRect(
                        color = edge,
                        topLeft = Offset(width / 2, width / 2),
                        size = size.copy(width = size.width - width, height = size.height - width),
                        cornerRadius = CornerRadius(8.dp.toPx() - width / 2),
                        style = Stroke(width, pathEffect = if (beat.isReached) null else PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx()))),
                    )
                }
                .focusProperties { canFocus = false }
                .clickable(onClick = onClick)
                .semantics { selected = isSelected }
                .padding(horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Text(
                text = beat.name,
                style = MaterialTheme.typography.bodyMedium,
                color = if (beat.isReached) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (!beat.isReached) {
                Text(
                    text = stringResource(Res.string.story_map_not_reached),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun EndOnMap(modifier: Modifier) = Box(
    modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainer, RoundedCornerShape(50)),
    contentAlignment = Alignment.Center,
) {
    Text(
        text = stringResource(Res.string.story_map_end),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
    )
}

private val SHAPE = RoundedCornerShape(8.dp)
private val DASHES = PathEffect.dashPathEffect(floatArrayOf(4f, 4f))
private const val LOOP_WIDTH = 28f
private const val ARROW_LENGTH = 7f
