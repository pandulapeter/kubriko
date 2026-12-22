/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.manager

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LongState
import androidx.compose.runtime.State
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.drawscope.withTransform
import com.pandulapeter.kubriko.actor.looks.TextureMeanColors
import com.pandulapeter.kubriko.helpers.TriangleBatchSupport
import com.pandulapeter.kubriko.helpers.extensions.minus
import com.pandulapeter.kubriko.helpers.extensions.transformViewport
import com.pandulapeter.kubriko.implementation.clearTexturePaints
import com.pandulapeter.kubriko.implementation.trimTexturePaints
import kotlinx.collections.immutable.ImmutableList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlin.math.abs
import kotlin.math.sqrt

/**
 * A scope of its own, so that a layer coming or going recomposes only the layers rather than rebuilding the
 * container's whole modifier chain (restarting its pointer handlers among others), and keyed by index, so that
 * one appearing in front of the others doesn't hand every later layer's node to a different layer.
 */
@Composable
internal fun Layers(
    layerIndices: StateFlow<ImmutableList<Int?>>,
    gameTime: State<Long>,
    managers: List<Manager>,
    viewportManager: ViewportManagerImpl,
    culler: ActorCuller,
    scope: CoroutineScope,
) {
    DisposableEffect(Unit) {
        TextureCacheOwners.enter()
        onDispose { TextureCacheOwners.leave() }
    }
    val layers = layerIndices.collectAsState().value
    layers.forEach { layerIndex ->
        key(layerIndex) {
            Layer(
                gameTime = gameTime,
                layerIndex = layerIndex,
                managers = managers,
                viewportManager = viewportManager,
                culler = culler,
                scope = scope,
            )
        }
    }
}

/**
 * How many viewports are drawing. The texture caches are shared by all of them and trimmed as they draw, so nothing would
 * empty the caches once the last one is gone. Used from composition only.
 */
private object TextureCacheOwners {
    private var count = 0

    fun enter() {
        count++
    }

    fun leave() {
        if (--count > 0) return
        clearTexturePaints()
        TextureMeanColors.clear()
    }
}

@Composable
private fun Layer(
    gameTime: State<Long>,
    layerIndex: Int?,
    managers: List<Manager>,
    viewportManager: ViewportManagerImpl,
    culler: ActorCuller,
    scope: CoroutineScope,
) {
    val drawer = remember { BatchedLayerDrawer() }
    val target = remember { CanvasLayerTarget() }
    Canvas(
        modifier = if (layerIndex == null) {
            Modifier.fillMaxSize().clipToBounds()
        } else {
            managers.fold(Modifier.fillMaxSize().clipToBounds()) { modifierToProcess, manager ->
                manager.processModifierInternal(modifierToProcess, layerIndex, gameTime)
            }
        },
        onDraw = {
            gameTime.readUnboxed()
            trimTexturePaints()
            TextureMeanColors.trim()
            val visibles = culler.sortedVisibleActorsByLayer[layerIndex]
            if (visibles.isNullOrEmpty()) {
                drawer.clear()
            } else {
                val viewportCenter = viewportManager.cameraPosition.value
                val viewportSize = viewportManager.size.value
                val scaleFactor = viewportManager.currentScaleFactor()
                val isTextureSampledPerVertex = TriangleBatchSupport.knownResult
                if (isTextureSampledPerVertex == null) TriangleBatchSupport.probeInBackground(scope)
                withTransform(
                    transformBlock = {
                        transformViewport(
                            viewportCenter = viewportCenter,
                            shiftedViewportOffset = (viewportSize / 2f) - viewportCenter,
                            viewportScaleFactor = scaleFactor,
                        )
                    },
                    drawBlock = {
                        target.drawScope = this
                        drawer.draw(
                            visibles = visibles,
                            target = target,
                            pixelsPerUnit = sqrt(abs(scaleFactor.horizontal * scaleFactor.vertical)),
                            isTextureSampledPerVertex = isTextureSampledPerVertex == true,
                        )
                        target.drawScope = null
                    },
                )
            }
            val overlays = culler.sortedOverlayActorsByLayer[layerIndex]
            if (!overlays.isNullOrEmpty()) {
                for (i in overlays.indices) {
                    with(overlays[i]) { drawToViewport() }
                }
            }
        }
    )
}

/**
 * The game time, read where the read is only there to invalidate the reader as the time advances. The engine's own is a
 * [LongState], read here as the primitive it holds: `value` would box it on every frame.
 */
internal fun State<Long>.readUnboxed(): Long = if (this is LongState) longValue else value
