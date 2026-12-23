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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.actor.traits.Dynamic
import com.pandulapeter.kubriko.actor.traits.Visible
import com.pandulapeter.kubriko.collision.extensions.slidingMovement
import com.pandulapeter.kubriko.collision.mask.CircleCollisionMask
import com.pandulapeter.kubriko.demoNavigation.implementation.managers.NavigationDemoManager
import com.pandulapeter.kubriko.helpers.extensions.angleTowards
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.helpers.extensions.length
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.navigation.NavigationManager
import com.pandulapeter.kubriko.navigation.NavigationObstacle
import com.pandulapeter.kubriko.navigation.NavigationPath
import com.pandulapeter.kubriko.navigation.Navigator
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize

/**
 * Walks from one place to another, asking its [Navigator] where to go next on every frame, and rests a little at each.
 */
internal class Walker(
    position: SceneOffset,
    val color: Color,
) : Visible, Dynamic, NavigationObstacle {
    override val body = BoxBody(initialPosition = position, initialSize = SceneSize(RADIUS * 2, RADIUS * 2))
    override val collisionMask = CircleCollisionMask(initialPosition = position, initialRadius = RADIUS)
    override val isAlwaysActive = true
    override val shouldClip = false
    private lateinit var navigator: Navigator
    private lateinit var manager: NavigationDemoManager
    private var destination = position
    private var restTimeInMilliseconds = 0
    private var isWalking = false

    /**
     * The way it is on, or null while it rests.
     */
    val path: NavigationPath? get() = if (isWalking) navigator.path else null

    override fun onAdded(kubriko: Kubriko) {
        manager = kubriko.get()
        // It is an obstacle for the others, so it says which one it is, not to be in its own way.
        navigator = kubriko.get<NavigationManager>().newNavigator(radius = RADIUS, walker = this)
    }

    fun walkTo(destination: SceneOffset) {
        this.destination = destination
        isWalking = true
    }

    override fun update(deltaTimeInMilliseconds: Int) {
        if (isWalking) {
            walk(deltaTimeInMilliseconds)
        } else {
            restTimeInMilliseconds -= deltaTimeInMilliseconds
            if (restTimeInMilliseconds <= 0) walkTo(manager.randomDestination())
            move(SceneOffset.Zero)
        }
    }

    private fun walk(deltaTimeInMilliseconds: Int) {
        val step = SPEED * deltaTimeInMilliseconds
        val next = navigator.update(body.position, destination, step, deltaTimeInMilliseconds)
        if (navigator.hasArrived) {
            // The way there would be shown again on the frame it sets off for the next place.
            navigator.reset()
            isWalking = false
            restTimeInMilliseconds = REST_TIME_IN_MILLISECONDS
            return
        }
        val offset = next - body.position
        val distance = offset.length()
        if (distance.raw > 0f) body.rotation = body.position.angleTowards(next)
        move(if (distance <= step) offset else offset * (step / distance).raw)
    }

    /**
     * What stands still is gone around, and what doesn't, others on their way or an obstacle being dragged, stops it here.
     */
    private fun move(movement: SceneOffset) {
        body.position += collisionMask.slidingMovement(movement, manager.collisionMasks)
        collisionMask.position = body.position
    }

    override fun DrawScope.draw() {
        drawCircle(color = color, radius = RADIUS.raw, center = bodyCenter)
        drawCircle(color = Color.Black, radius = RADIUS.raw, center = bodyCenter, style = outline)
        drawCircle(color = Color.Black, radius = EYE_RADIUS, center = leftEye)
        drawCircle(color = Color.Black, radius = EYE_RADIUS, center = rightEye)
    }

    companion object {
        val RADIUS = 22f.sceneUnit
        private val SPEED = 0.16f.sceneUnit
        private const val REST_TIME_IN_MILLISECONDS = 1_500
        private const val EYE_RADIUS = 3.5f
        private val outline = Stroke(width = 3f)
        private val bodyCenter = Offset(RADIUS.raw, RADIUS.raw)
        private val leftEye = Offset(RADIUS.raw * 1.5f, RADIUS.raw * 0.6f)
        private val rightEye = Offset(RADIUS.raw * 1.5f, RADIUS.raw * 1.4f)
    }
}
