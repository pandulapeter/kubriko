/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.shaders

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.unit.IntSize
import com.pandulapeter.kubriko.shaders.collection.BlurShader
import com.pandulapeter.kubriko.shaders.extensions.createRenderEffect
import com.pandulapeter.kubriko.shaders.extensions.drawGenerativeShader
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The shaders waiting to be drawn once as a [preparationPixel], in the order they were asked for. */
internal class ShaderPreparation {

    /** One request to draw [shader], so that asking for the same one again is told apart from the request before it. */
    class Request(val shader: Shader<*>)

    private val waiting = ArrayDeque<Request>()
    private val _current = MutableStateFlow<Request?>(null)
    private val _isPreparing = MutableStateFlow(false)

    /** What to draw now, or null once nothing is left. */
    val current: StateFlow<Request?> = _current.asStateFlow()

    val isPreparing: StateFlow<Boolean> = _isPreparing.asStateFlow()

    /** Queues [shaders] behind the ones already waiting, each instance once. */
    fun enqueue(shaders: Collection<Shader<*>>) {
        shaders.forEach { shader ->
            if (shader !is BlurShader && shader !== _current.value?.shader && waiting.none { it.shader === shader }) waiting.addLast(Request(shader))
        }
        if (_current.value == null) advance()
    }

    /** Moves on from [request], which has been drawn. Ignored unless it is the [current] one. */
    fun onDrawn(request: Request) {
        if (request === _current.value) advance()
    }

    private fun advance() {
        val next = waiting.removeFirstOrNull()
        _current.value = next
        _isPreparing.value = next != null
    }
}

/** Moves [preparation] on once its current shader has been drawn by [preparationPixel]. */
@Composable
internal fun ShaderPreparationEffect(preparation: ShaderPreparation) {
    val request = preparation.current.collectAsState().value ?: return
    // The first frame may be the one this was composed in, so only the second is sure to follow a draw.
    LaunchedEffect(request) {
        repeat(FRAMES_PER_SHADER) { withFrameNanos { } }
        preparation.onDrawn(request)
    }
}

/**
 * Draws [shader] over the top left pixel of the content.
 *
 * Meant for the scene-wide modifier, inside the effects applied there: a GPU program can depend on the target it is drawn into, and
 * those effects turn that into an offscreen layer. What a [ContentShader] reads is opaque on purpose, as Android skips a
 * render effect that has nothing to draw.
 */
internal fun Modifier.preparationPixel(shader: Shader<*>) = if (shader is ContentShader<*>) this then Modifier.drawWithCache {
    val layer = obtainGraphicsLayer()
    onDrawWithContent {
        drawContent()
        layer.record(size = IntSize(1, 1)) { drawRect(Color.Black) }
        layer.renderEffect = createRenderEffect(shader, Size(1f, 1f))
        drawLayer(layer)
    }
} else this then Modifier.drawWithContent {
    drawContent()
    inset(left = 0f, top = 0f, right = size.width - 1f, bottom = size.height - 1f) {
        drawGenerativeShader(shader, ignoresDrawBounds = true)
    }
}

private const val FRAMES_PER_SHADER = 2
