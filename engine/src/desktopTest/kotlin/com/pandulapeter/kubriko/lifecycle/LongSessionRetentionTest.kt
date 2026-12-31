/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.lifecycle

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.KubrikoViewport
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.actor.looks.RectangleLook
import com.pandulapeter.kubriko.actor.traits.Batched
import com.pandulapeter.kubriko.actor.traits.Dynamic
import com.pandulapeter.kubriko.actor.traits.Group
import com.pandulapeter.kubriko.actor.traits.Identifiable
import com.pandulapeter.kubriko.actor.traits.Overlay
import com.pandulapeter.kubriko.actor.traits.Unique
import com.pandulapeter.kubriko.actor.traits.Visible
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.ViewportManager
import com.pandulapeter.kubriko.manager.actorsOfType
import com.pandulapeter.kubriko.testFixtures.awaitProcessed
import com.pandulapeter.kubriko.testFixtures.countRetained
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize
import com.pandulapeter.kubriko.types.TargetFrameRate
import java.lang.ref.WeakReference
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertTrue

/** What is left of actors, viewports, and instances once a long session is done with them. */
class LongSessionRetentionTest {

    private val size = SceneSize(10f.sceneUnit, 10f.sceneUnit)

    private inner class Drawn(random: Random) : Visible, Dynamic {
        override val body = BoxBody(randomOffset(random), size)
        override val layerIndex = random.nextInt(3)
        override var drawingOrder = random.nextFloat()

        override fun update(deltaTimeInMilliseconds: Int) {
            drawingOrder = -body.position.y.raw
        }

        override fun DrawScope.draw() = drawRect(Color.Red)
    }

    private inner class InRuns(random: Random) : Batched {
        override val body = BoxBody(randomOffset(random), size)
        override val layerIndex = random.nextInt(3)
        override val look = RectangleLook(Color(random.nextInt()))
    }

    private class OnTop : Overlay, Unique {
        override fun DrawScope.drawToViewport() = drawRect(Color.Blue, size = Size(5f, 5f))
    }

    private class Named : Identifiable {
        override var name: String? = null
    }

    private class Several(override val actors: List<Actor>) : Group

    private fun randomOffset(random: Random) = SceneOffset(random.nextInt(-200, 200).sceneUnit, random.nextInt(-200, 200).sceneUnit)

    private var frame = 0L

    private fun ImageComposeScene.renderFrames(count: Int) = repeat(count) { render(frame++ * 16_000_000L).close() }

    /** Adds a wave of actors, plays it, and removes it, leaving nothing of it on the caller's stack. */
    private fun playWave(scene: ImageComposeScene, actorManager: ActorManager, random: Random): List<WeakReference<Actor>> {
        val children = List(5) { Drawn(random) }
        val actors: List<Actor> = List(20) { Drawn(random) } + List(20) { InRuns(random) } + OnTop() + Named() + Several(children)
        actorManager.add(actors)
        actorManager.awaitProcessed()
        scene.renderFrames(3)
        when (random.nextInt(3)) {
            0 -> actorManager.removeAll()
            1 -> actorManager.remove(actors)
            else -> actors.shuffled(random).forEach { actorManager.remove(it) }
        }
        actorManager.awaitProcessed()
        scene.renderFrames(3)
        return (actors + children).map { WeakReference(it) }
    }

    @Test
    fun removedActorsAreNotKept() {
        val seed = 7
        val random = Random(seed)
        val kubriko = Kubriko.newInstance(ViewportManager.newInstance(initialTargetFrameRate = TargetFrameRate.DisplayDefault))
        val scene = ImageComposeScene(width = 200, height = 200) { KubrikoViewport(kubriko = kubriko) }
        try {
            scene.renderFrames(5)
            val actorManager = kubriko.get<ActorManager>()
            actorManager.actorsOfType<Dynamic>()
            actorManager.actorsOfType<Batched>()
            val waves = List(200) { playWave(scene, actorManager, random) }
            scene.renderFrames(5)
            val retained = waves.map { it.countRetained() }
            assertTrue(retained.dropLast(1).sum() == 0, "seed=$seed retained of earlier waves: $retained")
        } finally {
            scene.close()
            kubriko.dispose()
        }
    }

    @Test
    fun viewportsEnteredAndLeftLeaveNothing() {
        val kubriko = Kubriko.newInstance(ViewportManager.newInstance(initialTargetFrameRate = TargetFrameRate.DisplayDefault))
        kubriko.get<ActorManager>().add(List(20) { InRuns(Random(it)) })
        var visit by mutableStateOf(0)
        val visits = ArrayList<WeakReference<Any>>()
        val scene = ImageComposeScene(width = 200, height = 200) {
            key(visit) { if (visit % 2 == 0) Visit(kubriko, visits) }
        }
        try {
            repeat(1_000) {
                scene.renderFrames(3)
                visit++
            }
            val retained = visits.countRetained(expected = 4)
            assertTrue(retained <= 4, "$retained of ${visits.size} modifiers and insets of viewports that left are still reachable")
        } finally {
            scene.close()
            kubriko.dispose()
        }
    }

    /** A viewport given a modifier and insets of its own, which are reachable for as long as anything of it is. */
    @Composable
    private fun Visit(kubriko: Kubriko, visits: MutableList<WeakReference<Any>>) {
        val modifier = remember { VisitModifier().also { visits += WeakReference<Any>(it) } }
        val insets = remember { VisitInsets().also { visits += WeakReference<Any>(it) } }
        Box(Modifier.size(150.dp)) { KubrikoViewport(modifier = modifier, kubriko = kubriko, windowInsets = insets) }
    }

    private class VisitModifier : Modifier.Element

    private class VisitInsets : WindowInsets {
        override fun getLeft(density: Density, layoutDirection: LayoutDirection) = 0

        override fun getTop(density: Density) = 0

        override fun getRight(density: Density, layoutDirection: LayoutDirection) = 0

        override fun getBottom(density: Density) = 0
    }

    private fun playInstance(scene: ImageComposeScene, show: (Kubriko?) -> Unit, random: Random): WeakReference<Kubriko> {
        val kubriko = Kubriko.newInstance()
        kubriko.get<ActorManager>().add(List(10) { Drawn(random) } + List(10) { InRuns(random) })
        show(kubriko)
        scene.renderFrames(3)
        show(null)
        if (random.nextBoolean()) scene.renderFrames(2)
        kubriko.dispose()
        scene.renderFrames(2)
        return WeakReference(kubriko)
    }

    @Test
    fun disposedInstancesAreNotKept() {
        var shown by mutableStateOf<Kubriko?>(null)
        val scene = ImageComposeScene(width = 200, height = 200) { shown?.let { key(it) { KubrikoViewport(kubriko = it) } } }
        try {
            val random = Random(11)
            val instances = List(500) { playInstance(scene, { shown = it }, random) }
            val retained = instances.countRetained(expected = 2)
            assertTrue(retained <= 2, "$retained of 500 disposed instances are still reachable")
        } finally {
            scene.close()
        }
    }
}
