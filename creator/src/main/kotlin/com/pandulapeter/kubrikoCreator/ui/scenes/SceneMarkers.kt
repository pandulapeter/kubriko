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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import com.pandulapeter.kubriko.actor.traits.Positionable
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneMarkerCode
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneView
import com.pandulapeter.kubrikoCreator.scenes.ActorStateEdits
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry

/**
 * A Marker of the Scene: where it is among the Scene's Actors, and its name, if it has one.
 */
internal data class SceneMarkerLabel(
    val index: Int,
    val id: String,
    val name: String?,
)

/**
 * The Markers among [entries], which the game draws nothing for, so the editor draws them.
 */
internal fun markersOf(entries: List<SceneActorEntry>): List<SceneMarkerLabel> = entries.mapIndexedNotNull { index, entry ->
    if (entry.typeId == SceneMarkerCode.NAME) SceneMarkerLabel(index, entry.id, ActorStateEdits.nameOf(entry.state)) else null
}

/**
 * How a Marker is drawn, in pixels, whatever the zoom.
 */
internal class MarkerStyle(
    val radius: Float,
    val strokeWidth: Float,
    val labelGap: Float,
    val color: Color,
    val selectedColor: Color,
    val fill: Color,
    text: TextStyle,
) {
    val stroke = Stroke(width = strokeWidth)
    val text = text.copy(color = color)
    val selectedText = text.copy(color = selectedColor)
}

/**
 * A Marker's name laid out in each color it is drawn in, measured once rather than on every frame the canvas draws.
 */
internal class MarkerLabelLayouts(
    val plain: TextLayoutResult,
    val selected: TextLayoutResult,
)

/**
 * The names of [markers] laid out in [style].
 */
internal fun layoutsOf(markers: List<SceneMarkerLabel>, style: MarkerStyle, textMeasurer: TextMeasurer): List<MarkerLabelLayouts?> = markers.map { marker ->
    marker.name?.let { MarkerLabelLayouts(textMeasurer.measure(it, style.text), textMeasurer.measure(it, style.selectedText)) }
}

/**
 * Draws each of [markers] where [view] has it, as a ring with its name ([labels],
 * in the same order) beside it, those among [selectedIds] in the selected color.
 */
internal fun DrawScope.drawSceneMarkers(
    markers: List<SceneMarkerLabel>,
    labels: List<MarkerLabelLayouts?>,
    view: SceneView,
    selectedIds: List<String>,
    style: MarkerStyle,
) {
    for (index in markers.indices) {
        val marker = markers[index]
        val actor = view.actors.getOrNull(marker.index) as? Positionable ?: continue
        val center = view.toScreen(actor.body.position)
        val isSelected = marker.id in selectedIds
        val color = if (isSelected) style.selectedColor else style.color
        drawCircle(color = style.fill, radius = style.radius, center = center)
        drawCircle(color = color, radius = style.radius, center = center, style = style.stroke)
        drawCircle(color = color, radius = style.strokeWidth, center = center)
        labels.getOrNull(index)?.let { label ->
            val layout = if (isSelected) label.selected else label.plain
            drawText(layout, topLeft = Offset(center.x + style.radius + style.labelGap, center.y - layout.size.height / 2f))
        }
    }
}
