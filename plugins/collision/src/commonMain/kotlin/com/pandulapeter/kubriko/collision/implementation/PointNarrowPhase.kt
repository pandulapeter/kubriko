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

import com.pandulapeter.kubriko.collision.CollisionResult
import com.pandulapeter.kubriko.collision.mask.CircleCollisionMask
import com.pandulapeter.kubriko.collision.mask.PolygonCollisionMask
import com.pandulapeter.kubriko.helpers.extensions.dot
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.math.sqrt

/**
 * The contact normal points from the point towards the circle's center, or the other way around when
 * [shouldFlipContactNormal] is set (the circle is mask A).
 */
internal fun checkPointToCircleCollision(
    point: SceneOffset,
    circle: CircleCollisionMask,
    shouldFlipContactNormal: Boolean,
    resultMode: Int,
    reusableResult: CollisionResult?,
): CollisionResult? {
    val normalX = circle.position.x.raw - point.x.raw
    val normalY = circle.position.y.raw - point.y.raw
    val radius = circle.radius.raw
    val distanceSquared = normalX * normalX + normalY * normalY
    if (distanceSquared >= radius * radius) {
        return null
    }
    if (resultMode == RESULT_NONE) {
        return COLLISION_DETECTED
    }
    val distance = sqrt(distanceSquared)
    val contactNormal = if (distance == 0f) {
        SceneOffset.Down
    } else {
        SceneOffset((normalX / distance).sceneUnit, (normalY / distance).sceneUnit)
    }
    return collisionResult(
        resultMode = resultMode,
        reusableResult = reusableResult,
        contact = point,
        contactNormal = if (shouldFlipContactNormal) -contactNormal else contactNormal,
        penetration = (radius - distance).sceneUnit,
    )
}

/**
 * The contact normal is the inward normal of the polygon face closest to the point, or the outward one when
 * [shouldFlipContactNormal] is set (the polygon is mask A).
 */
internal fun checkPointToPolygonCollision(
    point: SceneOffset,
    polygon: PolygonCollisionMask,
    shouldFlipContactNormal: Boolean,
    resultMode: Int,
    reusableResult: CollisionResult?,
): CollisionResult? {
    if (!polygon.isSceneOffsetInside(point)) {
        return null
    }
    if (resultMode == RESULT_NONE) {
        return COLLISION_DETECTED
    }
    val pointInPolygonSpace = polygon.transposedRotationMatrix.times(point - polygon.position)
    var separation = (-Float.MAX_VALUE).sceneUnit
    var faceNormalIndex = 0
    for (i in 0 until polygon.vertexCount) {
        val distance = polygon.normalAt(i).dot(pointInPolygonSpace - polygon.vertexAt(i))
        if (distance > separation) {
            separation = distance
            faceNormalIndex = i
        }
    }
    val outwardNormal = polygon.rotationMatrix.times(polygon.normalAt(faceNormalIndex))
    return collisionResult(
        resultMode = resultMode,
        reusableResult = reusableResult,
        contact = point,
        contactNormal = if (shouldFlipContactNormal) outwardNormal else -outwardNormal,
        penetration = -separation,
    )
}
