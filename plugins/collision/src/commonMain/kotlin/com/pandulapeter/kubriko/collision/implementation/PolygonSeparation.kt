/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.collision.implementation

import com.pandulapeter.kubriko.collision.mask.PolygonCollisionMask
import com.pandulapeter.kubriko.helpers.extensions.dot
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.types.SceneUnit

internal data class AxisData(
    var penetration: SceneUnit = (-Float.MAX_VALUE).sceneUnit,
    var referenceFaceIndex: Int = 0,
)

internal fun findAxisOfMinPenetration(
    data: AxisData,
    polygonA: PolygonCollisionMask,
    polygonB: PolygonCollisionMask,
) {
    var distance = (-Float.MAX_VALUE).sceneUnit
    var bestIndex = 0
    for (i in 0 until polygonA.vertexCount) {
        // Applies polygon A's orientation to its normals for calculation.
        val polyANormal = polygonA.rotationMatrix.times(polygonA.normalAt(i))

        // Rotates the normal by the clock wise rotation matrix of B to put the normal relative to the object space of polygon B
        // Polygon b is axis aligned and the normal is located according to this in the correct position in object space
        val objectPolyANormal = polygonB.transposedRotationMatrix.times(polyANormal)
        var bestProjection = Float.MAX_VALUE.sceneUnit
        var bestVertex = polygonB.vertexAt(0)

        // Finds the index of the most negative vertex relative to the normal of polygon A
        for (x in 0 until polygonB.vertexCount) {
            val vertex = polygonB.vertexAt(x)
            val projection = vertex.dot(objectPolyANormal)
            if (projection < bestProjection) {
                bestVertex = vertex
                bestProjection = projection
            }
        }

        // Distance of B to A in world space space
        val distanceOfBA = polygonA.position.minus(polygonB.position)

        // Best vertex relative to polygon B in object space
        val polyANormalVertex = polygonB.transposedRotationMatrix.times(polygonA.rotationMatrix.times(polygonA.vertexAt(i)) + distanceOfBA)

        // Distance between best vertex and polygon A's plane in object space
        val d = objectPolyANormal.dot(bestVertex.minus(polyANormalVertex))

        // Records penetration and vertex
        if (d > distance) {
            distance = d
            bestIndex = i
        }
    }
    data.penetration = distance
    data.referenceFaceIndex = bestIndex
}

internal fun selectionBias(a: SceneUnit, b: SceneUnit) = a >= b * BIAS_RELATIVE + a * BIAS_ABSOLUTE

private const val BIAS_RELATIVE = 0.95f
private const val BIAS_ABSOLUTE = 0.01f
