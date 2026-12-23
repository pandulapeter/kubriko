/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.demoNavigation.implementation.managers

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerId
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.traits.Unique
import com.pandulapeter.kubriko.collision.mask.CollisionMask
import com.pandulapeter.kubriko.demoNavigation.implementation.actors.Obstacle
import com.pandulapeter.kubriko.demoNavigation.implementation.actors.PathRenderer
import com.pandulapeter.kubriko.demoNavigation.implementation.actors.Walker
import com.pandulapeter.kubriko.demoNavigation.implementation.ui.NavigationDemoOverlay
import com.pandulapeter.kubriko.helpers.extensions.rad
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.helpers.extensions.toSceneOffset
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.Manager
import com.pandulapeter.kubriko.manager.ViewportManager
import com.pandulapeter.kubriko.navigation.NavigationManager
import com.pandulapeter.kubriko.pointerInput.PointerButton
import com.pandulapeter.kubriko.pointerInput.PointerButtonSet
import com.pandulapeter.kubriko.pointerInput.PointerInputAware
import com.pandulapeter.kubriko.shared.dismissLoadingWhen
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlin.random.Random

/**
 * Sets the scene, and lets the player drag the obstacles, or call everyone to a place by tapping it.
 */
internal class NavigationDemoManager(private val random: Random = Random.Default) : Manager(), PointerInputAware, Unique {
    private val actorManager by manager<ActorManager>()
    private val navigationManager by manager<NavigationManager>()
    private val viewportManager by manager<ViewportManager>()
    private val _shouldShowLoadingIndicator = MutableStateFlow(true)
    private val shouldShowLoadingIndicator = _shouldShowLoadingIndicator.asStateFlow()
    private val _arePathsVisible = MutableStateFlow(true)
    private val arePathsVisible = _arePathsVisible.asStateFlow()

    private val obstacles = createObstacles()
    private val walkers = createWalkers()
    private val pathRenderer = PathRenderer(walkers)

    /**
     * Everything a [Walker] can't move into.
     */
    val collisionMasks: List<CollisionMask> = obstacles.map { it.collisionMask } + walkers.map { it.collisionMask }

    private var heldObstacle: Obstacle? = null
    private var holdingPointerId: PointerId? = null
    private var holdOffset = SceneOffset.Zero

    override fun onInitialize(kubriko: Kubriko) {
        actorManager.allActors.dismissLoadingWhen(
            scope = scope,
            isLoaded = { it.size > 1 },
            onLoaded = { _shouldShowLoadingIndicator.update { false } },
        )
        actorManager.add(this, pathRenderer)
        actorManager.add(obstacles)
        actorManager.add(walkers)
    }

    @Composable
    override fun Composable(windowInsets: WindowInsets) = NavigationDemoOverlay(
        windowInsets = windowInsets,
        shouldShowLoadingIndicator = shouldShowLoadingIndicator.collectAsState().value,
        arePathsVisible = arePathsVisible.collectAsState().value,
        onPathsButtonPressed = ::togglePaths,
    )

    private fun togglePaths() {
        _arePathsVisible.update { !it }
        pathRenderer.isVisible = arePathsVisible.value
    }

    /**
     * A place on the screen where a [Walker] fits, or any if none is found quickly, which it then goes as near to as it can.
     */
    fun randomDestination(): SceneOffset {
        val topLeft = viewportManager.topLeft.value
        val bottomRight = viewportManager.bottomRight.value
        var destination = SceneOffset.Zero
        repeat(MAXIMUM_DESTINATION_ATTEMPTS) {
            destination = SceneOffset(
                x = randomBetween(topLeft.x.raw, bottomRight.x.raw).sceneUnit,
                y = randomBetween(topLeft.y.raw, bottomRight.y.raw).sceneUnit,
            )
            if (navigationManager.isFree(destination, Walker.RADIUS)) return destination
        }
        return destination
    }

    private fun randomBetween(start: Float, end: Float) = start + EDGE + random.nextFloat() * (end - start - 2 * EDGE).coerceAtLeast(0f)

    override fun onPointerPressed(pointerId: PointerId, screenOffset: Offset, button: PointerButton, pressedButtons: PointerButtonSet) {
        if (heldObstacle != null || !pressedButtons.isOnly(button)) return
        val pointerPosition = screenOffset.toSceneOffset(viewportManager)
        val obstacle = obstacles.lastOrNull { it.collisionMask.isSceneOffsetInside(pointerPosition) }
        if (obstacle == null) {
            walkers.forEach { it.walkTo(pointerPosition) }
        } else {
            obstacle.isHeld = true
            heldObstacle = obstacle
            holdingPointerId = pointerId
            holdOffset = obstacle.body.position - pointerPosition
        }
    }

    override fun onPointerOffsetChanged(pointerId: PointerId?, screenOffset: Offset) {
        if (pointerId == holdingPointerId) heldObstacle?.moveTo(screenOffset.toSceneOffset(viewportManager) + holdOffset)
    }

    override fun onPointerReleased(pointerId: PointerId, screenOffset: Offset, button: PointerButton, pressedButtons: PointerButtonSet) {
        if (pointerId != holdingPointerId || !pressedButtons.isEmpty) return
        heldObstacle?.isHeld = false
        heldObstacle = null
        holdingPointerId = null
    }

    private fun createObstacles() = listOf(
        // A room with a door on its right.
        createObstacle(x = -210f, y = -500f, width = 460f, height = 40f, hue = 210f),
        createObstacle(x = -210f, y = -100f, width = 460f, height = 40f, hue = 210f),
        createObstacle(x = -420f, y = -300f, width = 40f, height = 440f, hue = 210f),
        createObstacle(x = 0f, y = -430f, width = 40f, height = 120f, hue = 210f),
        createObstacle(x = 0f, y = -170f, width = 40f, height = 120f, hue = 210f),
        createObstacle(x = -200f, y = -300f, width = 90f, height = 90f, hue = 30f, isRound = true),
        createObstacle(x = 250f, y = -520f, width = 180f, height = 110f, hue = 130f, rotation = 0.5f, isRound = true),
        createObstacle(x = 290f, y = -160f, width = 260f, height = 50f, hue = 0f, rotation = -0.7f),
        createObstacle(x = -300f, y = 190f, width = 240f, height = 130f, hue = 130f, rotation = -0.3f, isRound = true),
        createObstacle(x = 40f, y = 110f, width = 150f, height = 150f, hue = 30f, isRound = true),
        createObstacle(x = 280f, y = 330f, width = 60f, height = 380f, hue = 0f, rotation = 0.2f),
        createObstacle(x = -60f, y = 420f, width = 340f, height = 60f, hue = 0f, rotation = 0.15f),
        createObstacle(x = -330f, y = 560f, width = 130f, height = 130f, hue = 280f, rotation = 0.8f),
        createObstacle(x = 90f, y = 640f, width = 110f, height = 110f, hue = 280f, rotation = 0.3f),
        // On both sides, for wide screens.
        createObstacle(x = -720f, y = -420f, width = 220f, height = 220f, hue = 130f, isRound = true),
        createObstacle(x = -1_000f, y = -80f, width = 60f, height = 420f, hue = 0f, rotation = -0.3f),
        createObstacle(x = -660f, y = 80f, width = 300f, height = 60f, hue = 0f, rotation = 0.4f),
        createObstacle(x = -820f, y = 480f, width = 260f, height = 160f, hue = 280f, rotation = 0.1f),
        createObstacle(x = 720f, y = -380f, width = 70f, height = 380f, hue = 0f, rotation = 0.35f),
        createObstacle(x = 1_020f, y = -120f, width = 200f, height = 200f, hue = 30f, isRound = true),
        createObstacle(x = 660f, y = 160f, width = 300f, height = 120f, hue = 280f, rotation = -0.2f),
        createObstacle(x = 900f, y = 500f, width = 320f, height = 150f, hue = 130f, rotation = 0.5f, isRound = true),
    )

    private fun createObstacle(x: Float, y: Float, width: Float, height: Float, hue: Float, rotation: Float = 0f, isRound: Boolean = false) = Obstacle(
        position = SceneOffset(x.sceneUnit, y.sceneUnit),
        size = SceneSize(width.sceneUnit, height.sceneUnit),
        rotation = rotation.rad,
        isRound = isRound,
        color = Color.hsv(hue, saturation = 0.35f, value = 0.8f),
    )

    private fun createWalkers() = List(WALKER_COUNT) { index ->
        Walker(
            position = SceneOffset(
                x = ((index % WALKERS_PER_ROW - (WALKERS_PER_ROW - 1) / 2f) * WALKER_SPACING).sceneUnit,
                y = (FIRST_ROW + index / WALKERS_PER_ROW * WALKER_SPACING).sceneUnit,
            ),
            color = Color.hsv(360f * index / WALKER_COUNT, saturation = 0.6f, value = 1f),
        )
    }

    private companion object {
        const val WALKER_COUNT = 24
        const val WALKERS_PER_ROW = 12
        const val WALKER_SPACING = 56f
        const val FIRST_ROW = -700f
        const val EDGE = 60f
        const val MAXIMUM_DESTINATION_ATTEMPTS = 10
    }
}
