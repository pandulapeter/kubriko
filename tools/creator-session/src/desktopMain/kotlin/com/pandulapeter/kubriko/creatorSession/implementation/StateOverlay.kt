/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.creatorSession.implementation

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.createFontFamilyResolver
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.sp
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.traits.Overlay
import com.pandulapeter.kubriko.actor.traits.Positionable
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.manager.ViewportManager

/**
 * Draws the name of each Actor's state above it, over everything the game draws, as [refresh] last found them: a frame only
 * looks up where the Actors are, and a name's text is laid out once.
 */
internal class StateOverlay : Overlay {
    override val layerIndex = Int.MAX_VALUE
    override val overlayDrawingOrder = -Float.MAX_VALUE

    /**
     * Whether the overlay is in the game, which a Scene change ends. Kubriko tells on a thread of its own.
     */
    @Volatile
    var isAdded = false
        private set
    private val labeled = ArrayList<Positionable>()
    private val states = ArrayList<String>()
    private val layouts = HashMap<String, TextLayoutResult>()
    private var layoutDensity = 0f
    private lateinit var viewportManager: ViewportManager

    /**
     * The Actors drawn with a state and their states, in the order they are drawn.
     */
    val labels: List<Pair<Positionable, String>> get() = labeled.zip(states)

    override fun onAdded(kubriko: Kubriko) {
        viewportManager = kubriko.get()
        isAdded = true
    }

    override fun onRemoved() {
        isAdded = false
    }

    /**
     * Draws those of [actors] that have a position and are in a state, as [stateOf] tells, from now on.
     */
    fun refresh(actors: List<Actor>, stateOf: (Actor) -> String?) {
        labeled.clear()
        states.clear()
        actors.forEach { actor ->
            if (actor is Positionable) {
                stateOf(actor)?.let { state ->
                    labeled += actor
                    states += state
                }
            }
        }
    }

    override fun DrawScope.drawToViewport() {
        if (labeled.isEmpty()) return
        if (layoutDensity != density || layouts.size > MAXIMUM_LAYOUT_COUNT) {
            layouts.clear()
            layoutDensity = density
        }
        val topLeft = viewportManager.topLeft.value
        val bottomRight = viewportManager.bottomRight.value
        val horizontalScale = size.width / (bottomRight.x.raw - topLeft.x.raw)
        val verticalScale = size.height / (bottomRight.y.raw - topLeft.y.raw)
        val padding = PADDING * density
        for (index in labeled.indices) {
            val bounds = labeled[index].body.axisAlignedBoundingBox
            val centerX = ((bounds.minXRaw + bounds.maxXRaw) / 2f - topLeft.x.raw) * horizontalScale
            val bottom = (bounds.minYRaw - topLeft.y.raw) * verticalScale - padding
            // Also false for a position that isn't a number.
            if (!(centerX > -size.width && centerX < size.width * 2f && bottom > -size.height && bottom < size.height * 2f)) continue
            val layout = layouts[states[index]] ?: layOut(states[index])
            val width = layout.size.width + padding * 2f
            val height = layout.size.height.toFloat()
            drawRoundRect(BACKGROUND, Offset(centerX - width / 2f, bottom - height), Size(width, height), CornerRadius(padding))
            drawText(layout, topLeft = Offset(centerX - layout.size.width / 2f, bottom - height))
        }
    }

    private fun DrawScope.layOut(state: String) =
        TextMeasurer(createFontFamilyResolver(), Density(density, fontScale), LayoutDirection.Ltr, cacheSize = 0)
            .measure(state, TextStyle(color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium), softWrap = false, maxLines = 1)
            .also { layouts[state] = it }

    private companion object {
        const val PADDING = 4f

        /**
         * More names than a game's states have, unless it makes them up as it goes.
         */
        const val MAXIMUM_LAYOUT_COUNT = 500
        val BACKGROUND = Color(0xB0000000)
    }
}
