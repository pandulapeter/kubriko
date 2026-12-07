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
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import com.pandulapeter.kubriko.actor.traits.Positionable
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneMarkerCode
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
    val text: TextStyle,
)

/**
 * Draws each of [markers] where [actors] (the Scene's created Actors, by index) has it, as a ring with its name beside it,
 * those among [selectedIds] in the selected color.
 */
internal fun DrawScope.drawSceneMarkers(
    markers: List<SceneMarkerLabel>,
    actors: List<Any?>,
    selectedIds: List<String>,
    style: MarkerStyle,
    textMeasurer: TextMeasurer,
    toScreen: (SceneOffset) -> Offset,
) {
    val stroke = Stroke(width = style.strokeWidth)
    for (marker in markers) {
        val actor = actors.getOrNull(marker.index) as? Positionable ?: continue
        val center = toScreen(actor.body.position)
        val color = if (marker.id in selectedIds) style.selectedColor else style.color
        drawCircle(color = style.fill, radius = style.radius, center = center)
        drawCircle(color = color, radius = style.radius, center = center, style = stroke)
        drawCircle(color = color, radius = style.strokeWidth, center = center)
        marker.name?.let { name ->
            val layout = textMeasurer.measure(name, style.text.copy(color = color))
            drawText(layout, topLeft = Offset(center.x + style.radius + style.labelGap, center.y - layout.size.height / 2f))
        }
    }
}
