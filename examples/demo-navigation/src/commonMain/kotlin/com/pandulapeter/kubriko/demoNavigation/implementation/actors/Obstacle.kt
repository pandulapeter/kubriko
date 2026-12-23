/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.demoNavigation.implementation.actors

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.actor.traits.Visible
import com.pandulapeter.kubriko.collision.mask.BoxCollisionMask
import com.pandulapeter.kubriko.collision.mask.EllipseCollisionMask
import com.pandulapeter.kubriko.navigation.NavigationObstacle
import com.pandulapeter.kubriko.types.AngleRadians
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize

/**
 * Something the [Walker]s go around, which the player can drag. The navigation plugin notices by itself when it is put down.
 */
internal class Obstacle(
    position: SceneOffset,
    size: SceneSize,
    rotation: AngleRadians,
    private val isRound: Boolean,
    private val color: Color,
) : Visible, NavigationObstacle {
    override val body = BoxBody(initialPosition = position, initialSize = size, initialRotation = rotation)
    override val collisionMask = if (isRound) {
        EllipseCollisionMask(initialPosition = position, initialSize = size).also { it.rotation = rotation }
    } else {
        BoxCollisionMask(initialPosition = position, initialSize = size).also { it.rotation = rotation }
    }
    override val drawingOrder = 1f
    override val shouldClip = false
    var isHeld = false

    fun moveTo(position: SceneOffset) {
        body.position = position
        collisionMask.position = position
    }

    override fun DrawScope.draw() {
        drawShape(color, Fill)
        drawShape(if (isHeld) Color.White else Color.Black, if (isHeld) heldOutline else outline)
    }

    private fun DrawScope.drawShape(color: Color, style: DrawStyle) = if (isRound) {
        drawOval(color = color, size = body.size.raw, style = style)
    } else {
        drawRoundRect(color = color, size = body.size.raw, cornerRadius = cornerRadius, style = style)
    }

    private companion object {
        val cornerRadius = CornerRadius(8f, 8f)
        val outline = Stroke(width = 3f)
        val heldOutline = Stroke(width = 6f)
    }
}
