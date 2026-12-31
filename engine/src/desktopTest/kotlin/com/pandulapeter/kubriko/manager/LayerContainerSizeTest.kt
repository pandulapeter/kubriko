/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.manager

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.KubrikoViewport
import com.pandulapeter.kubriko.actor.traits.Overlay
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.testFixtures.awaitCondition
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * How large the layers' container is, which the Managers' modifiers (a pointer handler, a scene-wide shader) apply to.
 */
class LayerContainerSizeTest {

    private object Something : Overlay {
        override fun DrawScope.drawToViewport() = Unit
    }

    /** Puts [modifier] on the container, and tells the size it has within and around it. */
    private class ContainerManager(private val modifier: Modifier) : Manager() {
        var outerSize = IntSize(-1, -1)
        var innerSize = IntSize(-1, -1)
        var hasLayer = false

        @Composable
        override fun processModifier(modifier: Modifier, layerIndex: Int?, gameTime: State<Long>) = if (layerIndex == null) {
            modifier.onSizeChanged { outerSize = it }.then(this.modifier).onSizeChanged { innerSize = it }
        } else {
            modifier.onSizeChanged { hasLayer = true }
        }
    }

    private data class Sizes(val container: IntSize, val content: IntSize, val viewport: IntSize)

    private val layouts = mapOf<String, @Composable (@Composable (Modifier) -> Unit) -> Unit>(
        "as large as the window" to { viewport -> viewport(Modifier) },
        "of a given size" to { viewport -> viewport(Modifier.size(120.dp, 80.dp)) },
        "wrapping its content" to { viewport -> viewport(Modifier.wrapContentSize()) },
        "padded" to { viewport -> viewport(Modifier.padding(16.dp)) },
        "in a box of a given size" to { viewport -> Box(Modifier.size(100.dp, 50.dp)) { viewport(Modifier.fillMaxSize()) } },
        "in a scrolling column" to { viewport -> Column(Modifier.verticalScroll(rememberScrollState())) { viewport(Modifier) } },
        "in a scrolling column, of a given height" to { viewport -> Column(Modifier.verticalScroll(rememberScrollState())) { BoxWithConstraints(Modifier.height(90.dp)) { viewport(Modifier) } } },
        "as high as its intrinsic height" to { viewport -> Box(Modifier.height(IntrinsicSize.Min)) { viewport(Modifier) } },
    )

    private val aspectRatioModes = listOf(
        ViewportManager.AspectRatioMode.Dynamic,
        ViewportManager.AspectRatioMode.FitHorizontal(100f.sceneUnit),
        ViewportManager.AspectRatioMode.Fixed(ratio = 0.5f, width = 100f.sceneUnit),
    )

    @Test
    fun theContainerIsAsLargeInAnEmptySceneAsWithALayer() = layouts.forEach { (name, layout) ->
        aspectRatioModes.forEach { aspectRatioMode ->
            assertEquals(sizesIn(layout, aspectRatioMode, Something), sizesIn(layout, aspectRatioMode, null), "$name, $aspectRatioMode")
        }
    }

    @Test
    fun theContainerFillsTheViewport() =
        assertEquals(Sizes(IntSize(300, 200), IntSize(300, 200), IntSize(300, 200)), sizesIn(layouts.getValue("as large as the window"), ViewportManager.AspectRatioMode.Dynamic, null))

    @Test
    fun aSizeAManagerGivesTheContainerIsKept() = listOf(Something, null).forEach { overlay ->
        val sizes = sizesIn(layouts.getValue("as large as the window"), ViewportManager.AspectRatioMode.Dynamic, overlay, Modifier.size(50.dp, 40.dp))
        assertEquals(Sizes(IntSize(50, 40), IntSize(50, 40), IntSize(300, 200)), sizes)
        val paddedSizes = sizesIn(layouts.getValue("as large as the window"), ViewportManager.AspectRatioMode.Dynamic, overlay, Modifier.padding(10.dp))
        assertEquals(Sizes(IntSize(300, 200), IntSize(280, 180), IntSize(300, 200)), paddedSizes)
    }

    private fun sizesIn(
        layout: @Composable (@Composable (Modifier) -> Unit) -> Unit,
        aspectRatioMode: ViewportManager.AspectRatioMode,
        overlay: Overlay?,
        containerModifier: Modifier = Modifier,
    ): Sizes {
        val container = ContainerManager(containerModifier)
        val viewportManager = ViewportManager.newInstance(aspectRatioMode = aspectRatioMode)
        val kubriko = Kubriko.newInstance(ActorManager.newInstance(initialActors = listOfNotNull(overlay)), viewportManager, container)
        val scene = ImageComposeScene(width = 300, height = 200) { layout { modifier -> KubrikoViewport(modifier = modifier, kubriko = kubriko) } }
        try {
            var frameCount = 0L
            fun render() = scene.render(frameCount++ * 16_000_000L).close()
            // A layer comes once its actor is added, on another thread.
            awaitCondition {
                render()
                container.hasLayer == (overlay != null)
            }
            repeat(5) { render() }
            val viewport = viewportManager.size.value
            return Sizes(container.outerSize, container.innerSize, IntSize(viewport.width.toInt(), viewport.height.toInt()))
        } finally {
            scene.close()
            kubriko.dispose()
        }
    }
}
