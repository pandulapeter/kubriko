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

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import kubriko.creator.generated.resources.Res
import kubriko.creator.generated.resources.scene_edges_bounds
import kubriko.creator.generated.resources.scene_edges_view
import kubriko.creator.generated.resources.scene_edges_view_of_window
import org.jetbrains.compose.resources.stringResource
import kotlin.math.floor

/**
 * How the lines of [SceneEdges] are drawn, in pixels, whatever the zoom, with what each is called laid out once.
 */
internal class SceneEdgesStyle(
    val strokeWidth: Float,
    val dash: Float,
    val gap: Float,
    val labelGap: Float,
    val originReach: Float,
    val outsideColor: Color,
    val boundsColor: Color,
    val viewColor: Color,
    val boundsLabel: TextLayoutResult,
    val viewLabel: TextLayoutResult,
) {
    val dashes: PathEffect = PathEffect.dashPathEffect(floatArrayOf(dash, gap))
}

@Composable
internal fun rememberSceneEdgesStyle(isViewOfWindow: Boolean): SceneEdgesStyle {
    val density = LocalDensity.current
    val boundsColor = MaterialTheme.colorScheme.outline
    val viewColor = MaterialTheme.colorScheme.tertiary.copy(alpha = VIEW_ALPHA)
    val outsideColor = MaterialTheme.colorScheme.scrim.copy(alpha = OUTSIDE_ALPHA)
    val text = MaterialTheme.typography.labelSmall
    val measurer = rememberTextMeasurer()
    val boundsLabelColor = MaterialTheme.colorScheme.onSurfaceVariant
    val boundsText = stringResource(Res.string.scene_edges_bounds)
    val viewText = stringResource(if (isViewOfWindow) Res.string.scene_edges_view_of_window else Res.string.scene_edges_view)
    return remember(density, outsideColor, boundsColor, boundsLabelColor, viewColor, text, measurer, boundsText, viewText) {
        with(density) {
            SceneEdgesStyle(
                strokeWidth = 1.dp.toPx(),
                dash = 6.dp.toPx(),
                gap = 4.dp.toPx(),
                labelGap = 4.dp.toPx(),
                originReach = 5.dp.toPx(),
                outsideColor = outsideColor,
                boundsColor = boundsColor,
                viewColor = viewColor,
                boundsLabel = measurer.measure(boundsText, text.copy(color = boundsLabelColor), softWrap = false),
                viewLabel = measurer.measure(viewText, text.copy(color = viewColor), softWrap = false),
            )
        }
    }
}

/**
 * Draws [edges]: the Scene's bounds with their name above them and what is outside them dimmed, what the game shows first
 * dashed, with its name inside it, each name only while its rectangle is wide enough on the screen to hold it, and a small
 * cross at 0, 0. [toScreen] converts scene units to pixels.
 */
internal fun DrawScope.drawSceneEdges(edges: SceneEdges, style: SceneEdgesStyle, toScreen: (Offset) -> Offset) {
    val bounds = edges.bounds?.onScreen(toScreen)
    if (bounds != null) {
        clipRect(bounds.left, bounds.top, bounds.right, bounds.bottom, ClipOp.Difference) { drawRect(style.outsideColor) }
    }
    edges.view?.onScreen(toScreen)?.let { view ->
        drawEdges(view, style.viewColor, style, isDashed = true)
        drawLabel(style.viewLabel, view, Offset(view.left + style.labelGap, view.top + style.labelGap), style)
    }
    if (bounds != null) {
        drawEdges(bounds, style.boundsColor, style, isDashed = false)
        drawLabel(style.boundsLabel, bounds, Offset(bounds.left, bounds.top - style.labelGap - style.boundsLabel.size.height), style)
    }
    drawOrigin(toScreen(Offset.Zero), style)
}

private fun DrawScope.drawOrigin(origin: Offset, style: SceneEdgesStyle) {
    val reach = style.originReach
    drawLine(style.boundsColor, Offset(origin.x - reach, origin.y), Offset(origin.x + reach, origin.y), style.strokeWidth)
    drawLine(style.boundsColor, Offset(origin.x, origin.y - reach), Offset(origin.x, origin.y + reach), style.strokeWidth)
}

private fun Rect.onScreen(toScreen: (Offset) -> Offset) = Rect(toScreen(topLeft), toScreen(bottomRight))

private fun DrawScope.drawLabel(label: TextLayoutResult, rect: Rect, topLeft: Offset, style: SceneEdgesStyle) {
    if (label.size.width + 2 * style.labelGap > rect.width) return
    if (topLeft.x > size.width || topLeft.y > size.height || topLeft.x + label.size.width < 0 || topLeft.y + label.size.height < 0) return
    drawText(label, topLeft = topLeft)
}

/**
 * Draws only the part of each side of [rect] that is on the canvas, so that zooming in never draws thousands of dashes past it,
 * which stay where they are on the side as it moves.
 */
private fun DrawScope.drawEdges(rect: Rect, color: Color, style: SceneEdgesStyle, isDashed: Boolean) {
    val pathEffect = if (isDashed) style.dashes else null
    val period = style.dash + style.gap
    val left = visibleStart(rect.left, period)
    val top = visibleStart(rect.top, period)
    val right = minOf(rect.right, size.width)
    val bottom = minOf(rect.bottom, size.height)
    if (left < right) {
        if (rect.top in 0f..size.height) drawLine(color, Offset(left, rect.top), Offset(right, rect.top), style.strokeWidth, pathEffect = pathEffect)
        if (rect.bottom in 0f..size.height) drawLine(color, Offset(left, rect.bottom), Offset(right, rect.bottom), style.strokeWidth, pathEffect = pathEffect)
    }
    if (top < bottom) {
        if (rect.left in 0f..size.width) drawLine(color, Offset(rect.left, top), Offset(rect.left, bottom), style.strokeWidth, pathEffect = pathEffect)
        if (rect.right in 0f..size.width) drawLine(color, Offset(rect.right, top), Offset(rect.right, bottom), style.strokeWidth, pathEffect = pathEffect)
    }
}

/**
 * Where to start drawing a side that starts at [start]: there, or if that is off the canvas, a whole number of [period]s after
 * it, just before the canvas.
 */
internal fun visibleStart(start: Float, period: Float): Float = if (start >= 0f) start else start + floor(-start / period) * period

private const val VIEW_ALPHA = 0.8f
private const val OUTSIDE_ALPHA = 0.12f
