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
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.actor.looks.CustomLook
import com.pandulapeter.kubriko.actor.looks.EllipseLook
import com.pandulapeter.kubriko.actor.looks.Look
import com.pandulapeter.kubriko.actor.looks.RectangleLook
import com.pandulapeter.kubriko.actor.looks.SpriteLook
import com.pandulapeter.kubriko.actor.traits.Batched
import com.pandulapeter.kubriko.actor.traits.Dynamic
import com.pandulapeter.kubriko.actor.traits.Overlay
import com.pandulapeter.kubriko.actor.traits.Visible
import com.pandulapeter.kubriko.helpers.TriangleBatch
import com.pandulapeter.kubriko.helpers.extensions.minus
import com.pandulapeter.kubriko.helpers.extensions.rad
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.helpers.extensions.transformViewport
import com.pandulapeter.kubriko.newTestKubriko
import com.pandulapeter.kubriko.testFixtures.registerSkiaGraphics
import com.pandulapeter.kubriko.types.Scale
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import org.junit.Assume
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Draws random scenes of plain and batched actors under overlays with real Skia, through the culler and the layer drawer, while
 * values of some of them are now and then ones no game means (NaN, infinite, zero, negative, enormous) and later the right ones
 * again. Nothing may throw, whatever the healthy actors cover has to stay covered, and once every value is right the picture has to be that of a
 * scene that never held another. Some scenes are far from the origin, where they have to cover what they do at it. `KUBRIKO_STRESS=1` tries many more seeds; a failure message starts with the one that
 * reproduces it.
 */
class BrokenDrawingInputTest {
    init {
        registerSkiaGraphics()
    }

    private val kubriko = newTestKubriko().first.also { it.viewportManager.updateSize(Size(IMAGE_SIZE.toFloat(), IMAGE_SIZE.toFloat())) }
    private val textures = List(2) { index ->
        ImageBitmap(8, 8).also { bitmap ->
            val paint = Paint().apply { color = if (index == 0) Color.Blue else Color.Red }
            Canvas(bitmap).drawRect(0f, 0f, 8f, 8f, paint)
        }
    }

    @AfterTest
    fun tearDown() = kubriko.dispose()

    /** What an actor is meant to look like, from which any number of equal actors can be built. */
    private inner class Specification(val index: Int, random: Random) {
        val kind = Kind.entries.random(random)
        private val x = random.between(-70f, 70f)
        private val y = random.between(-70f, 70f)
        val size = SceneSize(random.between(12f, 40f).sceneUnit, random.between(12f, 40f).sceneUnit)

        /** Null for the center of the size, which is what a body built without one has. */
        private val customPivot = if (random.nextBoolean()) null else SceneOffset(size.width * random.nextFloat(), size.height * random.nextFloat())
        val scale = if (random.nextBoolean()) Scale.Unit else Scale(random.between(0.6f, 1.5f), random.between(0.6f, 1.5f))
        val rotation = if (random.nextBoolean()) 0f.rad else random.between(-3f, 3f).rad
        val drawingOrder = random.nextInt(3).toFloat()
        val isAlwaysVisible = random.nextInt(4) == 0
        val color = listOf(Color.Red, Color.Green, Color.Blue, Color.Magenta, Color.Black).random(random)
        val texture = textures.random(random)

        fun positionFrom(origin: Float) = SceneOffset((origin + x).sceneUnit, (origin + y).sceneUnit)

        /** The pivot to build a body of [builtSize] with. */
        fun pivotFor(builtSize: SceneSize) = customPivot ?: builtSize.center

        fun build(origin: Float, builtLength: Float? = null) =
            if (kind == Kind.PLAIN) PlainActor(this, origin, builtLength) else BatchedActor(this, origin, builtLength, buildLook())

        private fun buildLook() = when (kind) {
            Kind.RECTANGLE, Kind.PLAIN -> RectangleLook(color)
            Kind.ELLIPSE -> EllipseLook(color)
            Kind.SPRITE -> SpriteLook(texture, filterQuality = FilterQuality.None)
            Kind.CUSTOM -> StrokeLook(color.toArgb(), texture.takeIf { index % 2 == 0 })
        }
    }

    private enum class Kind { PLAIN, RECTANGLE, ELLIPSE, SPRITE, CUSTOM }

    private sealed class TestActor(
        val specification: Specification,
        private val origin: Float,
        builtLength: Float?,
    ) : Actor, Visible, Dynamic {
        private val builtSize = builtLength?.let { SceneSize(it.sceneUnit, it.sceneUnit) } ?: specification.size
        override val body = BoxBody(
            initialPosition = specification.positionFrom(origin),
            initialSize = builtSize,
            initialPivot = specification.pivotFor(builtSize),
            initialScale = specification.scale,
            initialRotation = specification.rotation,
        )
        override var drawingOrder = specification.drawingOrder
        override val isAlwaysVisible = specification.isAlwaysVisible

        /** The values that are wrong now, for a failure to name. */
        val brokenValues = LinkedHashSet<String>().apply { if (builtLength != null) add("built $builtLength long") }

        /**
         * Whether the game or a size it had to be clamped to moved the pivot, which only the game can undo. A size that isn't finite
         * moves none.
         */
        private var hasMovedPivot = false

        fun breakBody(random: Random) {
            val value = random.brokenFloat()
            val other = if (random.nextBoolean()) value else random.between(-50f, 50f)
            when (random.nextInt(7)) {
                0 -> set("position", value, other) { body.position = SceneOffset(value.sceneUnit, other.sceneUnit) }
                1 -> set("size", value, other) {
                    body.size = SceneSize(value.sceneUnit, other.sceneUnit)
                    hasMovedPivot = true
                }
                2 -> set("scale", value, other) { body.scale = Scale(value, other) }
                3 -> set("rotation", value) { body.rotation = value.rad }
                4 -> lengthsThatAreNotFinite.random(random).let { set("size", it, it) { body.size = SceneSize(it.sceneUnit, it.sceneUnit) } }
                5 -> set("pivot", value, other) {
                    body.pivot = SceneOffset(value.sceneUnit, other.sceneUnit)
                    hasMovedPivot = true
                }
                else -> set("drawingOrder", value) { drawingOrder = value }
            }
        }

        protected fun set(name: String, vararg values: Any?, assignment: () -> Unit) {
            brokenValues += "$name=${values.joinToString()}"
            assignment()
        }

        abstract fun breakDrawing(random: Random)

        override fun update(deltaTimeInMilliseconds: Int) = Unit

        open fun heal() {
            brokenValues.clear()
            body.position = specification.positionFrom(origin)
            body.size = specification.size
            if (hasMovedPivot) body.pivot = specification.pivotFor(specification.size)
            hasMovedPivot = false
            body.scale = specification.scale
            body.rotation = specification.rotation
            drawingOrder = specification.drawingOrder
        }

        override fun toString() = "#${specification.index} ${specification.kind}${if (isAlwaysVisible) " always visible" else ""} $brokenValues"
    }

    private class PlainActor(
        specification: Specification,
        origin: Float,
        builtLength: Float?,
    ) : TestActor(specification, origin, builtLength) {
        private var strokeWidth = 0f

        override fun breakDrawing(random: Random) = random.brokenFloat().let { set("strokeWidth", it) { strokeWidth = it } }

        override fun heal() {
            super.heal()
            strokeWidth = 0f
        }

        override fun DrawScope.draw() {
            if (strokeWidth == 0f) {
                drawRect(specification.color, size = body.size.raw)
            } else {
                drawRect(specification.color, size = body.size.raw, style = Stroke(strokeWidth))
                drawLine(specification.color, Offset.Zero, Offset(strokeWidth, body.size.height.raw), strokeWidth)
            }
        }
    }

    /** Strokes across the body, one with a normal divided by a length that can be zero, and a quad of no area that samples [texture]. */
    private class StrokeLook(private val argb: Int, override val texture: ImageBitmap?) : CustomLook() {
        var halfWidth = HALF_WIDTH
        var normalLength = 1f
        var textureCoordinate = 0f

        override fun emit(batch: TriangleBatch, width: Float, height: Float, pixelsPerUnit: Float) {
            batch.addLine(4f, 4f, width - 4f, height - 4f, halfWidth, argb, isAntiAlias = true, pixelsPerUnit = pixelsPerUnit)
            val first = batch.addStrokeSection(4f, height / 2f, 0f, normalLength / normalLength, halfWidth, argb, false, pixelsPerUnit)
            val second = batch.addStrokeSection(width - 4f, height / 2f, 0f, 1f, halfWidth, argb, false, pixelsPerUnit)
            batch.addStrokePiece(first, second, isAntiAlias = false)
            if (texture != null) {
                val u = textureCoordinate
                batch.addTexturedQuad(4f, 4f, u, u, 4f, 4f, u, u, 4f, 4f, u, u, 4f, 4f, u, u, argb)
            }
        }
    }

    private class BatchedActor(
        specification: Specification,
        origin: Float,
        builtLength: Float?,
        override val look: Look,
    ) : TestActor(specification, origin, builtLength), Batched {
        override fun breakDrawing(random: Random) {
            val value = random.brokenFloat()
            when (val look = look) {
                is RectangleLook -> set("color", "unspecified") { look.color = Color.Unspecified }
                is EllipseLook -> set("color", "unspecified") { look.color = Color.Unspecified }
                is SpriteLook -> {
                    val coordinate = random.brokenInt()
                    val other = random.brokenInt()
                    when (random.nextInt(3)) {
                        0 -> set("texture", null) { look.texture = null }
                        1 -> set("srcOffset", coordinate, other) { look.srcOffset = IntOffset(coordinate, other) }
                        else -> set("srcSize", coordinate, other) { look.srcSize = IntSize(coordinate, other) }
                    }
                }
                is StrokeLook -> {
                    when {
                        random.nextBoolean() -> set("halfWidth", value) { look.halfWidth = value }
                        look.texture != null -> set("textureCoordinate", value) { look.textureCoordinate = value }
                        else -> set("normalLength", 0f) { look.normalLength = 0f }
                    }
                    look.invalidate()
                }
                is CustomLook -> Unit
            }
        }

        override fun heal() {
            super.heal()
            when (val look = look) {
                is RectangleLook -> look.color = specification.color
                is EllipseLook -> look.color = specification.color
                is SpriteLook -> {
                    look.texture = specification.texture
                    look.srcOffset = IntOffset.Zero
                    look.srcSize = IntSize.Zero
                }
                is StrokeLook -> {
                    look.halfWidth = HALF_WIDTH
                    look.normalLength = 1f
                    look.textureCoordinate = 0f
                    look.invalidate()
                }
                is CustomLook -> Unit
            }
        }
    }

    /** One of a few overlays covering each other in a corner, which are drawn whatever their order is. */
    private class TestBanner(private val index: Int) : Overlay {
        override var overlayDrawingOrder = index.toFloat()

        fun heal() {
            overlayDrawingOrder = index.toFloat()
        }

        override fun DrawScope.drawToViewport() =
            drawRect(BANNER_COLORS[index], topLeft = Offset(IMAGE_SIZE - 12f - index * 6f, IMAGE_SIZE - 12f), size = Size(12f, 12f))
    }

    /** The culler and the drawer of one layer, as the engine keeps them from frame to frame. */
    private inner class Stage(private val isTextureSampledPerVertex: Boolean) {
        private val visibleActors = PublishedActors<Visible>()
        private val dynamicActors = PublishedActors<Dynamic>()
        private val overlayActors = PublishedActors<Overlay>()
        private val visibleActorsWithinViewport = ActorListFlow<ImmutableList<Visible>>(persistentListOf())
        private val activeDynamicActors = ActorListFlow<ImmutableList<Dynamic>>(persistentListOf())
        private val drawer = BatchedLayerDrawer()
        private val target = CanvasLayerTarget()
        private val culler = ActorCuller(
            viewportManager = kubriko.viewportManager,
            metadataManager = kubriko.metadataManager,
            shouldUpdateActorsWhileNotRunning = false,
            farAwayActorSleepMargin = null,
            invisibleActorMinimumRefreshTimeInMillis = 0,
            shouldComposeLayers = true,
            dynamicActors = dynamicActors,
            visibleActors = visibleActors,
            overlayActors = overlayActors,
            _visibleActorsWithinViewport = visibleActorsWithinViewport,
            _activeDynamicActors = activeDynamicActors,
        )

        /** The actors that are not updated although they are in view, or could never put bounds that are NaN right again. */
        val wronglyAsleep
            get() = visibleActors.value.filter { actor ->
                val isInView = !actor.isAlwaysVisible && visibleActorsWithinViewport.value.any { it === actor }
                val bounds = actor.body.axisAlignedBoundingBox
                val hasNaNBounds = bounds.minXRaw.isNaN() || bounds.minYRaw.isNaN() || bounds.maxXRaw.isNaN() || bounds.maxYRaw.isNaN()
                (isInView || hasNaNBounds) && activeDynamicActors.value.none { it === actor }
            }

        fun draw(actors: List<TestActor>, banners: List<TestBanner>): IntArray {
            visibleActors.publish(actors)
            dynamicActors.publish(actors)
            overlayActors.publish(banners)
            culler.refreshAfterUpdate(shouldPutFarAwayActorsToSleep = true, didCullDynamicActorsBeforeUpdate = false)
            val viewportManager = kubriko.viewportManager
            val camera = viewportManager.cameraPosition.value
            val scale = viewportManager.currentScaleFactor()
            val bitmap = ImageBitmap(IMAGE_SIZE, IMAGE_SIZE)
            CanvasDrawScope().draw(Density(1f), LayoutDirection.Ltr, Canvas(bitmap), viewportManager.size.value) {
                drawRect(Color.White)
                withTransform({ transformViewport(camera, (size / 2f) - camera, scale) }) {
                    target.drawScope = this
                    drawer.draw(culler.sortedVisibleActorsByLayer[0].orEmpty(), target, sqrt(abs(scale.horizontal * scale.vertical)), isTextureSampledPerVertex)
                    target.drawScope = null
                }
                culler.sortedOverlayActorsByLayer[0].orEmpty().forEach { overlay -> with(overlay) { drawToViewport() } }
            }
            return IntArray(IMAGE_SIZE * IMAGE_SIZE).also { bitmap.readPixels(it) }
        }
    }

    private fun check(seed: Int) {
        val random = Random(seed)
        val isTextureSampledPerVertex = random.nextInt(4) > 0
        val origin = random.pickOrigin()
        // Apart from the scene's, so that what it adds changes nothing about the actors a seed stands for.
        val extraRandom = Random(seed.inv())
        val actors = List(random.nextInt(2, 14)) { Specification(it, random).build(origin, builtLength = extraRandom.pickBuiltLength()) }
        val banners = List(BANNER_COLORS.size, ::TestBanner)
        val stage = Stage(isTextureSampledPerVertex)
        var cameraX = 0f
        kubriko.viewportManager.setScaleFactor(1f)
        moveCamera(origin, cameraX)
        repeat(FRAME_COUNT) { frame ->
            if (random.nextInt(3) == 0) kubriko.viewportManager.setScaleFactor(random.pickZoom())
            if (random.nextInt(3) == 0) {
                val x = random.pickCameraCoordinate()
                moveCamera(origin, x)
                // The camera stays where it is when told to go somewhere that isn't finite.
                if (x.isFinite()) cameraX = x
            }
            val shouldBreak = frame % 3 != 2
            if (shouldBreak) {
                repeat(random.nextInt(1, 4)) {
                    actors.random(random).run { if (random.nextInt(3) == 0) breakDrawing(random) else breakBody(random) }
                }
                actors.filter { random.nextInt(4) == 0 }.forEach(TestActor::heal)
                banners.random(extraRandom).overlayDrawingOrder = extraRandom.brokenFloat()
            } else {
                actors.forEach(TestActor::heal)
                banners.forEach(TestBanner::heal)
            }
            val name = "Seed $seed at $origin, frame $frame, broken: ${actors.filter { it.brokenValues.isNotEmpty() }}"
            val picture = try {
                stage.draw(actors, banners)
            } catch (throwable: Throwable) {
                throw AssertionError("$name: drawing threw $throwable", throwable)
            }
            assertEquals(emptyList(), stage.wronglyAsleep, "$name: actors that sleep")
            val healthy = actors.filter { it.brokenValues.isEmpty() }
            val expected = Stage(isTextureSampledPerVertex).draw(healthy.map { it.specification.build(origin) }, List(banners.size, ::TestBanner))
            if (shouldBreak) {
                assertEquals(0, countMissing(expected, picture), "$name: pixels the healthy actors no longer cover")
            } else {
                assertEquals(0, expected.indices.count { expected[it] != picture[it] }, "$name: pixels that differ from a scene that was never broken")
                if (origin != 0f) {
                    moveCamera(0f, cameraX)
                    val actorsAtOrigin = actors.map { it.specification.build(0f) }
                    val atOrigin = Stage(isTextureSampledPerVertex).draw(actorsAtOrigin, banners)
                    val missing = atOrigin.indices.count {
                        isMissing(atOrigin, picture, it, SNAPPED_EDGE_TOLERANCE) && !isOnAnEdge(it, actorsAtOrigin, cameraX)
                    }
                    assertEquals(0, missing, "$name: pixels covered at the origin only")
                    moveCamera(origin, cameraX)
                }
            }
        }
    }

    private fun moveCamera(origin: Float, x: Float) =
        kubriko.viewportManager.setCameraPosition(SceneOffset((origin + x).sceneUnit, origin.sceneUnit))

    private fun countMissing(expected: IntArray, picture: IntArray) = expected.indices.count { isMissing(expected, picture, it, EDGE_TOLERANCE) }

    private fun isMissing(expected: IntArray, picture: IntArray, index: Int, tolerance: Int) =
        !isBackground(expected[index], tolerance) && picture[index] == WHITE

    /**
     * Whether a triangle of [actors] has an edge so near the center of the pixel at [index] that it is a matter of rounding which side
     * the center is on. The coordinates of a vertex are rounded to 1/256 at 64,000, and Skia rounds them to 1/64 of a pixel.
     */
    private fun isOnAnEdge(index: Int, actors: List<TestActor>, cameraX: Float): Boolean {
        val zoom = kubriko.viewportManager.currentScaleFactor().horizontal
        val x = (index % IMAGE_SIZE + 0.5f - IMAGE_SIZE / 2f) / zoom + cameraX
        val y = (index / IMAGE_SIZE + 0.5f - IMAGE_SIZE / 2f) / zoom
        return actors.filterIsInstance<BatchedActor>().any { actor ->
            val batch = actor.look.geometry.batch
            fun vertex(position: Int) = (batch.indices[position].toInt() and 0xFFFF).let { Offset(batch.positions[it * 2], batch.positions[it * 2 + 1]) }
            (0 until batch.indexCount).any { corner ->
                val nextCorner = if (corner % 3 == 2) corner - 2 else corner + 1
                distanceToSegment(Offset(x, y), vertex(corner), vertex(nextCorner)) * zoom < EDGE_ROUNDING
            }
        }
    }

    private fun distanceToSegment(point: Offset, start: Offset, end: Offset): Float {
        val direction = end - start
        val fromStart = point - start
        val position = (fromStart.x * direction.x + fromStart.y * direction.y) / direction.getDistanceSquared()
        return (fromStart - direction * (if (position.isNaN()) 0f else position.coerceIn(0f, 1f))).getDistance()
    }

    private fun isBackground(argb: Int, tolerance: Int) = (0..16 step 8).all { (argb shr it) and 0xFF > 255 - tolerance }

    @Test
    fun brokenActorsHideNoOthersAndDrawAgainOnceHealed() = (0 until 60).forEach(::check)

    @Test
    fun brokenActorsNeverHideOthers() {
        Assume.assumeTrue(System.getenv("KUBRIKO_STRESS") == "1")
        val firstSeed = Random.nextInt(1_000_000)
        repeat(3_000) { check(firstSeed + it) }
    }

    private companion object {
        const val IMAGE_SIZE = 160
        const val FRAME_COUNT = 12
        const val HALF_WIDTH = 3f

        /** How far from white a pixel still counts as nothing drawn, for the edges that are smoothed away. */
        const val EDGE_TOLERANCE = 64

        /**
         * The [EDGE_TOLERANCE] between two origins: less than half covered. Skia snaps the corners of a shape it smooths to quarters of a
         * pixel, so where rounding decides which one, a pixel can lose a quarter of its coverage, and what little is left with it.
         */
        const val SNAPPED_EDGE_TOLERANCE = 127
        const val WHITE = -1

        /** How far, in pixels, rounding may move an edge at the farthest origin and the largest zoom. */
        const val EDGE_ROUNDING = 0.1f

        val BANNER_COLORS = listOf(Color.Red, Color.Green, Color.Blue)

        val brokenFloats = listOf(
            Float.NaN, Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY, 0f, -0f, -1f, -0.001f, 1e-30f, 1e12f, 1e30f, Float.MAX_VALUE, -Float.MAX_VALUE,
        )
        val lengthsThatAreNotFinite = listOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY)
        val brokenInts = listOf(0, -1, -8, 1, 7, 9, 1_000, Int.MAX_VALUE, Int.MIN_VALUE)

        fun Random.between(from: Float, until: Float) = from + nextFloat() * (until - from)

        fun Random.brokenFloat() = brokenFloats.random(this)

        fun Random.brokenInt() = brokenInts.random(this)

        /** The length of the sides a body has until it gets its proper size, null for one built with that. */
        fun Random.pickBuiltLength() = if (nextInt(3) == 0) lengthsThatAreNotFinite.random(this) else null

        fun Random.pickOrigin() = listOf(0f, 0f, 0f, 16_000f, -64_000f).random(this)

        fun Random.pickZoom() = listOf(1f, 1f, 2f, 0.3f, 0f, -1f, Float.NaN, Float.POSITIVE_INFINITY).random(this)

        fun Random.pickCameraCoordinate() = listOf(0f, 0f, 20f, -30f, Float.NaN, Float.NEGATIVE_INFINITY).random(this)
    }
}
