/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.actor.body

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Stroke
import com.pandulapeter.kubriko.helpers.extensions.cos
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.helpers.extensions.sin
import com.pandulapeter.kubriko.types.AngleRadians
import com.pandulapeter.kubriko.types.Scale
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize
import kotlin.math.max
import kotlin.math.min

/**
 * A body type that represents a rectangular box in the scene.
 * It supports size, pivot, scaling, and rotation.
 *
 * @param initialPosition The initial position of the body.
 * @param initialSize The initial size of the box.
 * @param initialPivot The point within the box that serves as the center for rotation and scaling.
 * @param initialScale The initial horizontal and vertical scale.
 * @param initialRotation The initial rotation in radians.
 */
class BoxBody(
    initialPosition: SceneOffset = SceneOffset.Zero,
    initialSize: SceneSize = SceneSize.Zero,
    initialPivot: SceneOffset = initialSize.center,
    initialScale: Scale = Scale.Unit,
    initialRotation: AngleRadians = AngleRadians.Zero
) : PointBody(
    initialPosition = initialPosition,
) {
    /**
     * The dimensions of the box. Changing it keeps the [pivot] where it is (clamped to the new size), so a box that has to
     * stay centered on its [position] needs its [pivot] set to the new center too. A size that is NaN leaves the [pivot] as it is.
     */
    var size = initialSize
        set(value) {
            if (field != value) {
                field = value
                pivot = SceneOffset(pivot.x.raw.orNaNIfInfinite().sceneUnit, pivot.y.raw.orNaNIfInfinite().sceneUnit)
                isAxisAlignedBoundingBoxDirty = true
            }
        }

    /**
     * The point around which rotation and scaling are applied, relative to the box's top-left corner. It is the point of
     * the box that the [position] places in the scene. A coordinate that is NaN, or that is
     * infinite because the [size] was, becomes the center of the box once the [size] is finite.
     */
    var pivot = initialPivot.clampedWithin(size)
        set(value) {
            val newValue = value.clampedWithin(size)
            if (field != newValue) {
                field = newValue
                isAxisAlignedBoundingBoxDirty = true
            }
        }

    /**
     * The scale factor of the box.
     */
    var scale = initialScale
        set(value) {
            if (field != value) {
                field = value
                isAxisAlignedBoundingBoxDirty = true
            }
        }

    /**
     * The rotation of the box in radians.
     */
    var rotation = initialRotation
        set(value) {
            if (field != value) {
                field = value
                isAxisAlignedBoundingBoxDirty = true
            }
        }

    /**
     * Creates a copy of this [BoxBody] with optional new property values.
     */
    fun copyAsBoxBody(
        position: SceneOffset = this.position,
        size: SceneSize = this.size,
        pivot: SceneOffset = this.pivot,
        scale: Scale = this.scale,
        rotation: AngleRadians = this.rotation
    ) = BoxBody(
        initialPosition = position,
        initialSize = size,
        initialPivot = pivot,
        initialScale = scale,
        initialRotation = rotation,
    )

    /**
     * Raw float math on the four corners; building an Array<SceneOffset> here would box every
     * value class element, and this runs once per frame for every moving/rotating/scaling body.
     */
    override fun updateAxisAlignedBoundingBox(target: AxisAlignedBoundingBox) {
        val pivotX = pivot.x.raw
        val pivotY = pivot.y.raw
        // Corner coordinates scaled around the pivot: (0,0), (w,0), (0,h), (w,h)
        val scaledLeft = -pivotX * scale.horizontal
        val scaledTop = -pivotY * scale.vertical
        val scaledRight = (size.width.raw - pivotX) * scale.horizontal
        val scaledBottom = (size.height.raw - pivotY) * scale.vertical
        val minX: Float
        val minY: Float
        val maxX: Float
        val maxY: Float
        if (rotation == AngleRadians.Zero) {
            minX = minOf(scaledLeft, scaledRight) + pivotX
            minY = minOf(scaledTop, scaledBottom) + pivotY
            maxX = maxOf(scaledLeft, scaledRight) + pivotX
            maxY = maxOf(scaledTop, scaledBottom) + pivotY
        } else {
            val cos = rotation.cos
            val sin = rotation.sin
            val x0 = scaledLeft * cos - scaledTop * sin + pivotX
            val y0 = scaledLeft * sin + scaledTop * cos + pivotY
            val x1 = scaledRight * cos - scaledTop * sin + pivotX
            val y1 = scaledRight * sin + scaledTop * cos + pivotY
            val x2 = scaledLeft * cos - scaledBottom * sin + pivotX
            val y2 = scaledLeft * sin + scaledBottom * cos + pivotY
            val x3 = scaledRight * cos - scaledBottom * sin + pivotX
            val y3 = scaledRight * sin + scaledBottom * cos + pivotY
            // Nested two-argument calls: the four-argument overloads are vararg and would allocate a
            // FloatArray on every refresh.
            minX = minOf(minOf(x0, x1), minOf(x2, x3))
            minY = minOf(minOf(y0, y1), minOf(y2, y3))
            maxX = maxOf(maxOf(x0, x1), maxOf(x2, x3))
            maxY = maxOf(maxOf(y0, y1), maxOf(y2, y3))
        }
        val positionX = position.x.raw
        val positionY = position.y.raw
        target.update(
            min = SceneOffset(
                x = (minX - pivotX + positionX).sceneUnit,
                y = (minY - pivotY + positionY).sceneUnit,
            ),
            max = SceneOffset(
                x = (maxX - pivotX + positionX).sceneUnit,
                y = (maxY - pivotY + positionY).sceneUnit,
            ),
        )
    }

    override fun DrawScope.drawDebugBounds(color: Color, style: DrawStyle) = this@BoxBody.size.raw.let { size ->
        drawRect(
            color = color,
            size = size,
            style = style,
        )
        if (style is Stroke) {
            drawLine(
                color = color,
                start = Offset(pivot.x.raw, 0f),
                end = Offset(pivot.x.raw, size.height),
                strokeWidth = style.width,
            )
            drawLine(
                color = color,
                start = Offset(0f, pivot.y.raw),
                end = Offset(size.width, pivot.y.raw),
                strokeWidth = style.width,
            )
        }
    }
}

/**
 * The offset held inside a box of [size], as `clamp(min = SceneOffset.Zero, max = size.bottomRight)` does, without the
 * two boxed bounds that its nullable parameters cost on every write to a size or a pivot. A size that is NaN sets no
 * upper bound, and a coordinate that is NaN is centered.
 */
private fun SceneOffset.clampedWithin(size: SceneSize) = SceneOffset(
    x = x.raw.clampedWithin(size.width.raw).sceneUnit,
    y = y.raw.clampedWithin(size.height.raw).sceneUnit,
)

/** An infinite coordinate, which only a size that isn't finite lets through, says no more than NaN about where the pivot belongs. */
private fun Float.orNaNIfInfinite() = if (isInfinite()) Float.NaN else this

private fun Float.clampedWithin(length: Float) = max(
    0f,
    when {
        isNaN() -> length / 2f
        length.isNaN() -> this
        else -> min(length, this)
    },
)
