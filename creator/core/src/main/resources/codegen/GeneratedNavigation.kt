/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.generated

import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.collision.mask.CollisionMask
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneUnit
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * How the Blocks that walk a solid Actor to a place take it around the other solid Actors, through Kubriko's navigation
 * plugin. Walking allocates nothing.
 */
object GeneratedNavigation {
    /**
     * An Actor that may be solid, which others walk around while it stands still.
     */
    interface Obstacle :
        GeneratedSolids.Solid,
        com.pandulapeter.kubriko.navigation.NavigationObstacle {
        override val isNavigationObstacle: Boolean get() = _isInTheWay
    }

    /**
     * What one Actor keeps for walking around the others.
     */
    class Walker {
        private lateinit var kubriko: Kubriko
        private var manager: com.pandulapeter.kubriko.navigation.NavigationManager? = null
        private var navigator: com.pandulapeter.kubriko.navigation.Navigator? = null

        /**
         * How much room the Actor needed on the last frame it walked on.
         */
        private var lastRadius = 0f
        private var radius = 0f
        private var reach = 0f
        private var side = 0f

        /**
         * Whether it left the end of the way around the others to go straight to its place, since only its own shape fits
         * there, which place that is, how near it got, and for how long it hasn't got nearer.
         */
        private var isOnLastStretch = false
        private var lastPlace = SceneOffset.Zero
        private var nearest = Float.POSITIVE_INFINITY
        private var heldUpFor = 0

        /**
         * What the Actor stays inside.
         */
        private var topLeft = SceneOffset(Float.NEGATIVE_INFINITY.sceneUnit, Float.NEGATIVE_INFINITY.sceneUnit)
        private var bottomRight = SceneOffset(Float.POSITIVE_INFINITY.sceneUnit, Float.POSITIVE_INFINITY.sceneUnit)

        /**
         * Whether the last [next] found the Actor as near to its place as it gets, which isn't there.
         */
        var isAtEnd = false
            private set

        /**
         * To be called as its Actor is added to [kubriko].
         */
        fun enter(kubriko: Kubriko) {
            this.kubriko = kubriko
            manager = null
            navigator = null
            isAtEnd = false
            isOnLastStretch = false
            nearest = Float.POSITIVE_INFINITY
        }

        /**
         * Keeps the ways of an Actor that stays inside the Scene inside these edges of it from the next frame on.
         */
        fun stayInside(left: SceneUnit, top: SceneUnit, right: SceneUnit, bottom: SceneUnit) {
            topLeft = SceneOffset(left, top)
            bottomRight = SceneOffset(right, bottom)
        }

        /**
         * Where [actor], whose Walker this is, goes straight to on this frame on its way to [x] and [y] at [speed]: the place
         * itself if nothing is in between or the Actor isn't solid, and where the Actor is once it [isAtEnd].
         */
        fun next(actor: Obstacle, x: Float, y: Float, speed: Float, deltaTimeInMilliseconds: Int): SceneOffset {
            isAtEnd = false
            val place = SceneOffset(x.sceneUnit, y.sceneUnit)
            if (!actor._isInTheWay || !measure(actor.collisionMask)) return place
            val navigator = navigatorOf(actor)
            val position = actor.body.position
            val toCenter = centerOf(actor) - position
            val step = if (speed > 0f) speed * deltaTimeInMilliseconds.coerceAtMost(GeneratedMovement.MAXIMUM_STEP_IN_MILLISECONDS) / 1000f else 0f
            val destination = place + toCenter
            navigator.confineTo(topLeft, bottomRight)
            val next = navigator.update(position + toCenter, destination, step.sceneUnit, deltaTimeInMilliseconds)
            val endsAtPlace = navigator.end == destination
            if (endsAtPlace || !(navigator.hasArrived || isOnLastStretch)) {
                isOnLastStretch = false
                nearest = Float.POSITIVE_INFINITY
                // It lands on the place itself, not on what is left of it after going to the center and back.
                return if (endsAtPlace && (navigator.hasArrived || next == destination)) place else next - toCenter
            }
            // Its own shape may fit where a circle around it doesn't.
            isOnLastStretch = getsNearer(place, place - position, step, deltaTimeInMilliseconds) && canGo(actor, place - position)
            if (isOnLastStretch) return place
            isAtEnd = true
            return position
        }

        /**
         * Whether the Actor, which is [offset] away from [place], still got nearer to it lately.
         */
        private fun getsNearer(place: SceneOffset, offset: SceneOffset, step: Float, deltaTimeInMilliseconds: Int): Boolean {
            val distance = sqrt(offset.x.raw * offset.x.raw + offset.y.raw * offset.y.raw)
            if (place != lastPlace || distance < nearest - step * PROGRESS_SHARE) {
                lastPlace = place
                nearest = distance
                heldUpFor = 0
            } else if (heldUpFor < HELD_UP_AFTER_IN_MILLISECONDS) {
                heldUpFor += deltaTimeInMilliseconds
            }
            return heldUpFor < HELD_UP_AFTER_IN_MILLISECONDS
        }

        /**
         * Whether [actor] fits where moving by [movement] takes it, with nothing solid on the straight way there that it wouldn't
         * slide past, which something is taken to be if that is far.
         */
        private fun canGo(actor: Obstacle, movement: SceneOffset): Boolean {
            val partCount = max(1f, ceil(sqrt(movement.x.raw * movement.x.raw + movement.y.raw * movement.y.raw) * 2 / side))
            if (!(partCount <= MAXIMUM_CHECKED_PART_COUNT)) return false
            for (part in 1 until partCount.toInt()) {
                if (!actor._solid.isFreeAt(actor, movement * (part / partCount), depth = side * SLIDING_SHARE)) return false
            }
            return actor._solid.isFreeAt(actor, movement, depth = 0f)
        }

        /**
         * Whether [actor], whose Walker this is, fits at [x] and [y].
         */
        fun fits(actor: Obstacle, x: Float, y: Float): Boolean {
            if (!actor._isInTheWay || !measure(actor.collisionMask) || !(x + y).isFinite()) return true
            val center = SceneOffset(x.sceneUnit, y.sceneUnit) + centerOf(actor) - actor.body.position
            val isInside = center.x - radius.sceneUnit >= topLeft.x && center.x + radius.sceneUnit <= bottomRight.x && center.y - radius.sceneUnit >= topLeft.y && center.y + radius.sceneUnit <= bottomRight.y
            return isInside && managerOf().isFree(center, radius.sceneUnit, actor)
        }

        private fun managerOf() = manager ?: kubriko.get<com.pandulapeter.kubriko.navigation.NavigationManager>().also { manager = it }

        /**
         * The Actor's navigator, made anew for its size only once that stopped changing, since its way is lost with it.
         */
        private fun navigatorOf(actor: Obstacle): com.pandulapeter.kubriko.navigation.Navigator {
            val current = navigator
            val isSteady = isAbout(radius, lastRadius)
            lastRadius = radius
            if (current == null) return managerOf().newNavigator(radius.sceneUnit, actor, reach.sceneUnit).also { navigator = it }
            if (isSteady && !(isAbout(radius, current.radius.raw) && isAbout(reach, current.reach.raw))) current.resize(radius.sceneUnit, reach.sceneUnit)
            return current
        }

        /**
         * The middle of [actor], which is where its place is measured from only if that is its pivot.
         */
        private fun centerOf(actor: Obstacle): SceneOffset {
            val body = actor.body
            if (body !is BoxBody) return body.position
            val bounds = body.axisAlignedBoundingBox
            return (bounds.min + bounds.max) / 2
        }

        /**
         * Works out the [radius], the [reach], and the shorter [side] of [mask]: whether it has any.
         */
        private fun measure(mask: CollisionMask): Boolean {
            val width: Float
            val height: Float
            var isTurned = false
            when (mask) {
                is com.pandulapeter.kubriko.collision.mask.CircleCollisionMask -> {
                    width = mask.radius.raw * 2
                    height = width
                }
                is com.pandulapeter.kubriko.collision.mask.BoxCollisionMask -> {
                    width = mask.size.width.raw
                    height = mask.size.height.raw
                    isTurned = abs(sin(mask.rotation.raw * 2)) > ALIGNED_SINE
                }
                is com.pandulapeter.kubriko.collision.mask.EllipseCollisionMask -> {
                    width = mask.size.width.raw
                    height = mask.size.height.raw
                }
                else -> {
                    val bounds = mask.axisAlignedBoundingBox
                    width = bounds.max.x.raw - bounds.min.x.raw
                    height = bounds.max.y.raw - bounds.min.y.raw
                }
            }
            side = min(width, height)
            val isRound = mask is com.pandulapeter.kubriko.collision.mask.CircleCollisionMask || mask is com.pandulapeter.kubriko.collision.mask.EllipseCollisionMask
            val half = max(width, height) / 2
            reach = if (isRound) half else max(half, sqrt(width * width + height * height) / 2)
            radius = if (isTurned) reach else half
            return side > 0f && reach.isFinite()
        }

        private companion object {
            /**
             * How far from a quarter turn a box counts as standing straight, as the sine of twice the angle.
             */
            const val ALIGNED_SINE = 0.001f

            /**
             * The share a size may differ by to count as the same.
             */
            const val SAME_SIZE_SHARE = 0.01f

            /**
             * The share of a step that counts as getting nearer, and how long going without it counts as being held up.
             */
            const val PROGRESS_SHARE = 0.1f
            const val HELD_UP_AFTER_IN_MILLISECONDS = 500

            /**
             * How many parts of a straight way, each half as long as the Actor is wide, are checked at most.
             */
            const val MAXIMUM_CHECKED_PART_COUNT = 16

            /**
             * The share of its shorter side an Actor may reach into another on its way and still be taken to slide past it.
             */
            const val SLIDING_SHARE = 0.25f

            fun isAbout(size: Float, other: Float) = abs(size - other) <= other * SAME_SIZE_SHARE
        }
    }
}
