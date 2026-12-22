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

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.KubrikoViewport
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.actor.traits.LayerAware
import com.pandulapeter.kubriko.actor.traits.Overlay
import com.pandulapeter.kubriko.actor.traits.Visible
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.testFixtures.awaitCondition
import com.pandulapeter.kubriko.types.SceneSize
import kotlin.test.Test

class RuntimeLayerChangeTest {

    private interface MovingActor {
        var layerIndex: Int?
        var isDrawn: Boolean
    }

    private class MovingVisible : Visible, MovingActor {
        override val body = BoxBody(initialSize = SceneSize(10f.sceneUnit, 10f.sceneUnit))
        override var layerIndex: Int? = 0
        override var isDrawn = false

        override fun DrawScope.draw() {
            isDrawn = true
        }
    }

    private class MovingOverlay : Overlay, MovingActor {
        override var layerIndex: Int? = 0
        override var isDrawn = false

        override fun DrawScope.drawToViewport() {
            isDrawn = true
        }
    }

    private fun <T> assertDrawnOnANewLayer(actor: T) where T : LayerAware, T : MovingActor {
        val kubriko = Kubriko.newInstance(ActorManager.newInstance(initialActors = listOf(actor)))
        val scene = ImageComposeScene(width = 200, height = 200) { KubrikoViewport(modifier = Modifier.fillMaxSize(), kubriko = kubriko) }
        var frameCount = 0L
        fun render() = scene.render(frameCount++ * 16_000_000L).close()
        fun renderUntilDrawn() {
            actor.isDrawn = false
            awaitCondition {
                render()
                actor.isDrawn
            }
        }
        try {
            renderUntilDrawn()
            actor.layerIndex = 7
            // The layer it left may keep drawing it until the next cull.
            repeat(20) { render() }
            renderUntilDrawn()
        } finally {
            scene.close()
            kubriko.dispose()
        }
    }

    @Test
    fun anActorMovedToALayerOfItsOwnIsDrawnThere() = assertDrawnOnANewLayer(MovingVisible())

    @Test
    fun anOverlayMovedToALayerOfItsOwnIsDrawnThere() = assertDrawnOnANewLayer(MovingOverlay())
}
