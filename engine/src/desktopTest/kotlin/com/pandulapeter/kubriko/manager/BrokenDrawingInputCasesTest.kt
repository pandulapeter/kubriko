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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Canvas
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.actor.body.PointBody
import com.pandulapeter.kubriko.actor.looks.CustomLook
import com.pandulapeter.kubriko.actor.looks.EllipseLook
import com.pandulapeter.kubriko.actor.looks.RectangleLook
import com.pandulapeter.kubriko.actor.traits.Dynamic
import com.pandulapeter.kubriko.actor.traits.Overlay
import com.pandulapeter.kubriko.actor.traits.Positionable
import com.pandulapeter.kubriko.actor.traits.Visible
import com.pandulapeter.kubriko.helpers.TriangleBatch
import com.pandulapeter.kubriko.helpers.extensions.rad
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.newTestKubriko
import com.pandulapeter.kubriko.testFixtures.awaitProcessed
import com.pandulapeter.kubriko.testFixtures.measureAllocatedBytesPerRun
import com.pandulapeter.kubriko.testFixtures.registerSkiaGraphics
import com.pandulapeter.kubriko.types.Scale
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize
import kotlinx.collections.immutable.persistentListOf
import java.lang.reflect.Proxy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Single broken values, each with what it must not do to the rest of the scene or to the actor once it is right again. */
class BrokenDrawingInputCasesTest {
    init {
        registerSkiaGraphics()
    }

    private fun coveredPixels(actors: List<Visible>, originX: Float = 0f, originY: Float = 0f, zoom: Float = 1f): Int {
        val bitmap = ImageBitmap(100, 100)
        val target = CanvasLayerTarget()
        CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), Size(100f, 100f)) {
            withTransform({
                scale(zoom, zoom, Offset.Zero)
                translate(-originX, -originY)
            }) {
                target.drawScope = this
                BatchedLayerDrawer().draw(actors, target, pixelsPerUnit = zoom, isTextureSampledPerVertex = true)
            }
        }
        return IntArray(100 * 100).also { bitmap.readPixels(it) }.count { it != 0 }
    }

    private fun healthyActor() = TestBatched(RectangleLook(Color.Red), size = 20f).apply { body.position = at(30f, 30f) }

    private fun at(x: Float, y: Float) = SceneOffset(x.sceneUnit, y.sceneUnit)

    private class ZeroVectorLook : CustomLook() {
        override fun emit(batch: TriangleBatch, width: Float, height: Float, pixelsPerUnit: Float) {
            val length = 0f
            batch.addLine(0f, 0f, 10f * (0f / length), 0f, halfWidth = 1f, argbA = -1)
        }
    }

    @Test
    fun aCustomLookEmittingNaNHidesNoOtherActor() =
        assertEquals(coveredPixels(listOf(healthyActor())), coveredPixels(listOf(healthyActor(), TestBatched(ZeroVectorLook()))))

    /** Finite where it is emitted, and past what a Float holds once the canvas zooms in on it. */
    private class EnormousLook : CustomLook() {
        override fun emit(batch: TriangleBatch, width: Float, height: Float, pixelsPerUnit: Float) =
            batch.addTriangle(0f, 0f, Float.MAX_VALUE, 0f, 0f, 1f, argb = -1)
    }

    @Test
    fun aVertexTheZoomTakesPastTheLargestFloatHidesNoOtherActor() =
        assertEquals(coveredPixels(listOf(healthyActor()), zoom = 2f), coveredPixels(listOf(healthyActor(), TestBatched(EnormousLook())), zoom = 2f))

    private class TexturedLook(override val texture: ImageBitmap, private val u: Float) : CustomLook() {
        override fun emit(batch: TriangleBatch, width: Float, height: Float, pixelsPerUnit: Float) = batch.addTexturedQuad(
            0f, 0f, u, 0f,
            width, 0f, u, 0f,
            width, height, u, 0f,
            0f, height, u, 0f,
            argb = -1,
        )
    }

    @Test
    fun textureCoordinatesThatAreNotFiniteHideNoOtherActor() {
        val texture = ImageBitmap(8, 8).also { Canvas(it).drawRect(0f, 0f, 8f, 8f, Paint().apply { color = Color.Blue }) }
        fun healthy() = TestBatched(TexturedLook(texture, 0f), size = 20f).apply { body.position = at(30f, 30f) }

        for (u in listOf(Float.NaN, Float.POSITIVE_INFINITY)) {
            val broken = TestBatched(TexturedLook(texture, u))
            assertTrue(coveredPixels(listOf(healthy(), broken)) >= coveredPixels(listOf(healthy())), "$u")
        }
    }

    private class SmoothLineLook : CustomLook() {
        override fun emit(batch: TriangleBatch, width: Float, height: Float, pixelsPerUnit: Float) =
            batch.addLine(0f, 0f, width, height, halfWidth = 1f, argbA = -1, isAntiAlias = true, pixelsPerUnit = pixelsPerUnit)
    }

    @Test
    fun anActorScaledDownToNothingHidesNoOther() {
        val shrunk = TestBatched(SmoothLineLook()).apply { body.scale = Scale.Zero }

        assertEquals(coveredPixels(listOf(healthyActor())), coveredPixels(listOf(healthyActor(), shrunk)))
    }

    @Test
    fun anInfinitelyScaledActorHidesNoOther() {
        val broken = TestBatched(RectangleLook(Color.Blue)).apply { body.scale = Scale(Float.POSITIVE_INFINITY, 1f) }

        assertTrue(coveredPixels(listOf(healthyActor(), broken)) >= coveredPixels(listOf(healthyActor())))
    }

    @Test
    fun aCustomLookIsNotAskedForGeometryOfNoArea() {
        val look = QuadsLook(1)

        coveredPixels(listOf(TestBatched(look).apply { body.scale = Scale(1f, 0f) }))

        assertEquals(0, look.emitCount)
    }

    /** Android and the web's bridge, told that there are no indices, would take every three vertices for a triangle. */
    @Test
    fun aBatchOfVerticesWithoutTrianglesDrawsNothing() {
        val batch = TriangleBatch().apply { repeat(3) { addVertex(it * 10f, it * it * 10f, argb = -1) } }
        val untouchable = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(Canvas::class.java)) { _, method, _ -> error("${method.name} was called") } as Canvas

        batch.draw(untouchable)
    }

    @Test
    fun aBodyWhoseSizeWasNaNForAFrameHasItsBoundsBack() {
        val body = BoxBody(initialPosition = at(5f, 5f), initialSize = SceneSize(10f.sceneUnit, 10f.sceneUnit))

        body.size = SceneSize(Float.NaN.sceneUnit, Float.NaN.sceneUnit)
        body.size = SceneSize(10f.sceneUnit, 10f.sceneUnit)

        assertTrue(body.axisAlignedBoundingBox.maxXRaw.isFinite(), "The pivot is ${body.pivot}")
    }

    private class Follower : Actor, Visible, Dynamic {
        override val body = BoxBody(initialSize = SceneSize(10f.sceneUnit, 10f.sceneUnit))
        var divisor = 1f

        override fun update(deltaTimeInMilliseconds: Int) {
            body.position = SceneOffset((0f / divisor).sceneUnit, 0f.sceneUnit)
        }

        override fun DrawScope.draw() = Unit
    }

    /** Broken for a single frame at every place in the culling interval, so that one of them is the cull. */
    @Test
    fun anActorThatComputesItsPositionAnewIsBackAfterOneBrokenFrame() {
        val stuck = (0 until 10).filter { brokenFrame ->
            val (kubriko, tickSource) = newTestKubriko()
            val actor = Follower()
            kubriko.actorManager.add(actor)
            kubriko.actorManager.awaitProcessed()
            repeat(20 + brokenFrame) { tickSource.tick(16) }
            actor.divisor = 0f
            tickSource.tick(16)
            actor.divisor = 1f
            repeat(100) { tickSource.tick(16) }
            val isStuck = actor !in kubriko.actorManager.visibleActorsWithinViewport.value
            kubriko.dispose()
            isStuck
        }

        assertEquals(emptyList(), stuck, "The broken frames after which the actor never came back")
    }

    private class ParkedActor(x: Float) : Actor, Positionable, Dynamic {
        override val body = PointBody(SceneOffset(x.sceneUnit, 0f.sceneUnit))
        var updateCount = 0

        override fun update(deltaTimeInMilliseconds: Int) {
            updateCount++
        }
    }

    @Test
    fun anActorParkedAtInfinitySleeps() {
        val (kubriko, tickSource) = newTestKubriko()
        kubriko.viewportManager.updateSize(Size(100f, 100f))
        val actors = listOf(Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY).map(::ParkedActor)
        kubriko.actorManager.add(actors)
        kubriko.actorManager.awaitProcessed()

        repeat(20) { tickSource.tick(16) }

        assertEquals(listOf(0, 0), actors.map { it.updateCount })
        kubriko.dispose()
    }

    @Test
    fun smallBatchedActorsFarFromTheOriginAreDrawn() {
        val missing = mutableListOf<String>()
        for (origin in listOf(0f, 4_000f, 8_000f, 16_000f, 32_000f, 64_000f, 100_000f)) for (size in listOf(4f, 8f, 16f, 32f)) {
            listOf(RectangleLook(Color.Red), EllipseLook(Color.Red)).forEach { look ->
                val invisible = (0 until 200).count { step ->
                    val actor = TestBatched(look, size = size)
                    actor.body.position = at(origin + 50f + step * 0.13f, origin + 50f + step * 0.07f)
                    actor.body.rotation = if (step % 2 == 0) 0f.rad else 0.3f.rad
                    coveredPixels(listOf(actor), origin, origin) < size * size * 0.5f
                }
                if (invisible > 0) missing += "${look::class.simpleName} of $size at $origin: $invisible of 200 positions"
            }
        }

        assertEquals(emptyList(), missing)
    }

    private class PlainRectangle(size: Float) : Actor, Visible {
        override val body = BoxBody(initialSize = SceneSize(size.sceneUnit, size.sceneUnit))

        override fun DrawScope.draw() = drawRect(Color.Red, size = body.size.raw)
    }

    @Test
    fun smallPlainActorsFarFromTheOriginAreDrawn() {
        val invisible = (0 until 200).count { step ->
            val actor = PlainRectangle(8f)
            actor.body.position = at(64_050f + step * 0.13f, 64_050f + step * 0.07f)
            coveredPixels(listOf(actor), 64_000f, 64_000f) < 32
        }

        assertEquals(0, invisible)
    }

    private fun measureCulling(visibleOrder: Float, overlayOrder: Float): Double {
        val kubriko = newTestKubriko().first
        val visibleActors = PublishedActors<Visible>().apply { publish(List(50) { TestVisible(0f, 0f, drawingOrder = visibleOrder) }) }
        val overlayActors = PublishedActors<Overlay>().apply { publish(List(5) { TestOverlay(overlayOrder) }) }
        val culler = ActorCuller(
            viewportManager = kubriko.viewportManager,
            metadataManager = kubriko.metadataManager,
            shouldUpdateActorsWhileNotRunning = false,
            farAwayActorSleepMargin = null,
            invisibleActorMinimumRefreshTimeInMillis = 0,
            shouldComposeLayers = true,
            dynamicActors = PublishedActors<Dynamic>(),
            visibleActors = visibleActors,
            overlayActors = overlayActors,
            _visibleActorsWithinViewport = ActorListFlow(persistentListOf()),
            _activeDynamicActors = ActorListFlow(persistentListOf()),
        )
        return measureAllocatedBytesPerRun(warmUpRuns = 3_000, measuredRuns = 500) { culler.refreshAfterUpdate(false, false) }.also { kubriko.dispose() }
    }

    @Test
    fun aNaNDrawingOrderAllocatesNothing() {
        val healthy = measureCulling(0f, 0f)
        val visible = measureCulling(Float.NaN, 0f)
        val overlay = measureCulling(0f, Float.NaN)

        assertTrue(visible <= healthy + 1 && overlay <= healthy + 1, "Per tick: $healthy B healthy, $visible B with a NaN drawingOrder, $overlay B with a NaN overlayDrawingOrder")
    }
}
