/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime
import androidx.compose.runtime.BroadcastFrameClock
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.actor.looks.SpriteLook
import com.pandulapeter.kubriko.actor.traits.Disposable
import com.pandulapeter.kubriko.actor.traits.LayerAware
import com.pandulapeter.kubriko.actor.traits.Visible
import com.pandulapeter.kubriko.creator.CreatorEntryPoint
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.helpers.extensions.rad
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.sceneEditor.Editable
import com.pandulapeter.kubriko.sceneEditor.EditableMetadata
import com.pandulapeter.kubriko.serialization.Serializable
import com.pandulapeter.kubriko.testFixtures.awaitProcessed
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize
import com.pandulapeter.kubrikoCreator.actors.ActorShape
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneMarkerCode
import com.pandulapeter.kubrikoCreator.sceneRuntime.generated.SceneMarker
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.float
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.awt.image.BufferedImage
import java.io.File
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.imageio.ImageIO
import kotlin.io.path.createTempDirectory
import kotlin.math.PI
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class SceneViewTest {
    private val view = SceneView(
        object : CreatorEntryPoint {
            override fun createSerializationManager() = EditableMetadata.newSerializationManagerInstance(
                EditableMetadata(
                    typeId = TYPE_ID,
                    deserializeState = { BoxState(it) },
                    instantiate = { BoxState(SceneDocument.blockBuiltState(it.x.raw, it.y.raw, SIZE, SIZE)) },
                ),
                SceneMarker.metadata,
            )
        },
    )

    @AfterTest
    fun tearDown() {
        view.dispose()
        createdBoxes.clear()
        onBoxCreated = {}
    }

    @Test
    fun aClickPicksTheActorUnderIt() = runTest {
        view.load(listOf(box("a", 0f, 0f), box("b", 100f, 0f)))
        assertEquals("a", pickAt(0f, 0f))
        assertEquals("b", pickAt(100f, 0f))
        assertNull(pickAt(50f, 0f))
    }

    @Test
    fun aTurnedActorIsPickedWhereItIsAndNotInTheEmptyCornersOfItsBounds() = runTest {
        view.load(listOf(box("under", 0f, 0f), box("turned", 0f, 0f)))
        (view.actorOf("turned")!!.body as BoxBody).rotation = (PI / 4).toFloat().rad
        assertEquals("turned", pickAt(0f, 0f))
        assertEquals("turned", pickAt(13f, 0f), "Its corner reaches past the box it was before it was turned.")
        assertEquals("under", pickAt(9f, 9f), "The corner of its bounds is empty, so the click goes to what is under it.")
        assertNull(pickAt(13f, 13f))
    }

    @Test
    fun aRectangleSelectsATurnedActorOnlyWhereItIsAndNotInTheEmptyCornersOfItsBounds() = runTest {
        view.load(listOf(box("under", 0f, 0f), box("turned", 0f, 0f)))
        (view.actorOf("turned")!!.body as BoxBody).rotation = (PI / 4).toFloat().rad
        assertEquals(listOf("under", "turned"), view.actorIdsWithin(6f, 6f, 30f, 30f))
        assertEquals(listOf("turned"), view.actorIdsWithin(13f, -30f, 30f, 30f), "Its corner reaches past the box it was before it was turned.")
        assertEquals(emptyList(), view.actorIdsWithin(11f, 11f, 30f, 30f), "The corner of its bounds is empty.")
    }

    @Test
    fun hiddenAndLockedLayersCantBePickedSelectedByABoxOrSelectedAll() = runTest {
        view.load(listOf(box("a", 0f, 0f, layer = 2), box("b", 0f, 0f, layer = 1), box("c", 100f, 0f, layer = null), box("d", 300f, 0f)))
        assertEquals(listOf(null, 1, 2), view.layerIndices)
        assertEquals("a", pickAt(0f, 0f))
        view.setLayerFilter(SceneLayerFilter(locked = setOf(2)))
        assertEquals("b", pickAt(0f, 0f))
        assertEquals(listOf("b", "c"), view.actorIdsWithin(-50f, -50f, 150f, 50f))
        view.setLayerFilter(SceneLayerFilter(hidden = setOf(0, 1), locked = setOf(null, 0, 2)))
        assertNull(pickAt(0f, 0f))
        assertEquals(listOf("d"), view.drawnActorIds(), "An Actor on no layer is left as it is.")
        assertEquals(false, view.isPickable("c"))
        view.setLayerFilter(SceneLayerFilter())
        assertEquals(listOf("a", "b", "c", "d"), view.drawnActorIds())
    }

    @Test
    fun aMarkerIsPickedWithinAFewPixelsOfItWhateverTheZoomAndAheadOfWhatIsDrawnUnderIt() = runTest {
        val marker = SceneActorEntry(SceneMarkerCode.NAME, SceneDocument.markerState(0f, 0f), "m")
        view.load(listOf(box("a", 0f, 0f), marker))
        assertTrue(view.hasMarkers)
        assertTrue(view.isMarker("m"))
        assertEquals(false, view.isMarker("a"))
        assertEquals(null, view.frameOf("m"), "A Marker has no handles.")
        view.camera = SceneCamera(SceneOffset.Zero, 0.2f)
        val center = view.toScreen(SceneOffset.Zero)
        assertEquals("m", view.actorIdAt(center + Offset(SceneView.MARKER_PICK_RADIUS - 1f, 0f)))
        assertNull(view.actorIdAt(center + Offset(SceneView.MARKER_PICK_RADIUS + 2f, 0f)), "Further away, it is far outside the point it is in the Scene.")
        assertEquals("m", view.actorIdAt(center), "It is picked ahead of the Actor drawn under it.")
        view.setLayerFilter(SceneLayerFilter(hidden = setOf(0), locked = setOf(0)))
        assertEquals("m", view.actorIdAt(center), "A Marker is on no layer.")
        view.setLayerFilter(SceneLayerFilter())
        view.load(listOf(box("a", 0f, 0f)))
        assertEquals("a", view.actorIdAt(center), "A Marker the Scene no longer has is picked no more.")
    }

    @Test
    fun centeringOnAnActorMovesTheCameraToItsMiddleAndKeepsTheZoom() = runTest {
        view.load(listOf(box("a", 0f, 0f), box("b", 300f, -40f)))
        view.camera = SceneCamera(SceneOffset.Zero, 2f)
        view.centerOn("b")
        assertEquals(SceneCamera(SceneOffset(300f.sceneUnit, (-40f).sceneUnit), 2f), view.camera)
        view.centerOn("ghost")
        assertEquals(SceneOffset(300f.sceneUnit, (-40f).sceneUnit), view.camera.position)
    }

    @Test
    fun aPointOfTheSceneIsOnThePixelThatShowsItHoweverFarAwayAndZoomedIn() {
        view.viewportManager.setHeadlessSize(Size(800f, 600f))
        listOf(0.1f, 1f, 10f).forEach { zoom ->
            listOf(SceneOffset.Zero, SceneOffset(20_000f.sceneUnit, (-8_000f).sceneUnit)).forEach { position ->
                view.camera = SceneCamera(position, zoom)
                listOf(Offset.Zero, Offset(1f, 1f), Offset(400f, 300f), Offset(790f, 20f)).forEach { pixel ->
                    val shown = view.toScreen(view.toScene(pixel))
                    assertEquals(0f, (shown - pixel).getDistance(), absoluteTolerance = 0.1f, "$pixel at $position and $zoom is at $shown")
                }
            }
        }
    }

    @Test
    fun zoomedOutAPixelIsMoreOfTheSceneAndActorsArePickedWhereTheyAreDrawn() = runTest {
        view.load(listOf(box("a", 0f, 0f), box("b", 100f, 0f)))
        view.camera = SceneCamera(SceneOffset.Zero, 0.5f)
        val origin = view.toScene(Offset.Zero)
        assertEquals(200f, (view.toScene(Offset(100f, 0f)).x - origin.x).raw, 0.01f)
        assertEquals(50f, view.toScreen(SceneOffset(100f.sceneUnit, 0f.sceneUnit)).x - view.toScreen(SceneOffset.Zero).x, 0.01f)
        assertEquals("b", pickAt(100f, 0f))
        assertNull(pickAt(50f, 0f))
    }

    @Test
    fun aMovedActorIsPickedWhereItIsNowWithoutBeingCreatedAgain() = runTest {
        view.load(listOf(box("a", 0f, 0f), box("b", 100f, 0f)))
        pickAt(0f, 0f)
        val moved = view.actorOf("a")
        view.load(listOf(box("a", 300f, 300f), box("b", 100f, 0f)))
        assertSame(moved, view.actorOf("a"))
        assertNull(pickAt(0f, 0f))
        assertEquals("a", pickAt(300f, 300f))
        assertEquals("b", pickAt(100f, 0f))
    }

    @Test
    fun addedAndRemovedActorsArePickedOrNot() = runTest {
        view.load(listOf(box("a", 0f, 0f), box("b", 100f, 0f)))
        pickAt(0f, 0f)
        view.load(listOf(box("b", 100f, 0f), box("c", 200f, 0f)))
        assertNull(pickAt(0f, 0f))
        assertEquals("b", pickAt(100f, 0f))
        assertEquals("c", pickAt(200f, 0f))
        assertEquals("c", view.entryOf("c")?.id)
        assertNull(view.actorOf("a"))
    }

    @Test
    fun aNewOrderCreatesOnlyTheActorsFromWhereItChangedAgain() = runTest {
        view.load(listOf(box("a", 0f, 0f), box("b", 100f, 0f), box("c", 200f, 0f), box("d", 300f, 0f)))
        assertEquals("a", pickAt(0f, 0f))
        val before = listOf("a", "b", "c", "d").associateWith { view.actorOf(it) }
        view.load(listOf(box("a", 0f, 0f), box("c", 200f, 0f), box("b", 100f, 0f), box("d", 300f, 0f)))
        assertSame(before["a"], view.actorOf("a"))
        assertSame(before["c"], view.actorOf("c"))
        listOf("b", "d").forEach { assertNotSame(before[it], view.actorOf(it)) }
        assertEquals("a", pickAt(0f, 0f))
        assertEquals("b", pickAt(100f, 0f))
        assertEquals("c", pickAt(200f, 0f))
        assertEquals("d", pickAt(300f, 0f))
    }

    @Test
    fun aReorderAlsoCreatesAgainAnActorDrawnOutOfOrderSinceItChanged() = runTest {
        view.load(listOf(box("a", 0f, 0f), box("b", 100f, 0f), box("c", 200f, 0f)))
        view.load(listOf(box("a", 50f, 50f).copy(state = SceneDocument.blockBuiltState(0f, 0f, SIZE * 2, SIZE)), box("b", 100f, 0f), box("c", 200f, 0f)))
        val changed = view.actorOf("a")
        val b = view.actorOf("b")
        view.load(listOf(view.entryOf("a")!!, box("c", 200f, 0f), box("b", 100f, 0f)))
        assertSame(changed, view.actorOf("a"))
        assertNotSame(b, view.actorOf("b"))
        assertEquals("c", pickAt(200f, 0f))
    }

    @Test
    fun aChangedActorDrawnOnTopOfAnotherIsPicked() = runTest {
        view.load(listOf(box("a", 0f, 0f), box("b", 5f, 5f)))
        assertEquals("b", pickAt(3f, 3f))
        view.load(listOf(box("a", 0f, 0f).copy(state = SceneDocument.blockBuiltState(0f, 0f, SIZE + 1f, SIZE)), box("b", 5f, 5f)))
        assertEquals("a", pickAt(3f, 3f))
    }

    @Test
    fun aChangedActorKeepsItsPlaceAmongThoseOfItsLayerAndDrawingOrder() = runTest {
        val scene = listOf(drawnBox("a", 0f), drawnBox("b", 5f), drawnBox("c", 200f), drawnBox("d", 5f, drawingOrder = 1f), drawnBox("e", 400f, layer = 1), box("f", 300f, 0f))
        view.load(scene)
        val before = scene.associate { it.id to view.actorOf(it.id) }
        view.load(listOf(drawnBox("a", 0f, size = SIZE + 1f)) + scene.drop(1))
        listOf("a", "b", "c").forEach { assertNotSame(before[it], view.actorOf(it), it) }
        listOf("d", "e", "f").forEach { assertSame(before[it], view.actorOf(it), it) }
        assertEquals("b", pickAt(3f, 0f), "the Actor after it in the Scene stays drawn over it")
        val c = view.actorOf("c")
        view.load(listOf(view.entryOf("a")!!, drawnBox("b", 6f)) + scene.drop(2))
        assertSame(c, view.actorOf("c"), "an Actor elsewhere in the Scene is created again only while one before it is")
    }

    @Test
    fun aMovedActorAfterAChangedOneOfItsDrawingOrderIsCreatedWhereItMovedTo() = runTest {
        view.load(listOf(drawnBox("a", 0f), drawnBox("b", 100f)))
        view.load(listOf(drawnBox("a", 0f, size = SIZE + 1f), drawnBox("b", 150f)))
        assertEquals("b", pickAt(150f, 0f))
        assertNull(pickAt(100f, 0f))
    }

    @Test
    fun ofOverlappingActorsTheLaterOneIsPicked() = runTest {
        view.load(listOf(box("a", 0f, 0f), box("b", 5f, 5f)))
        assertEquals("b", pickAt(3f, 3f))
        view.load(listOf(box("b", 5f, 5f), box("a", 0f, 0f)))
        assertEquals("a", pickAt(3f, 3f))
    }

    @Test
    fun actorsOfPreviewedTypesAreDrawnFromTheirLookUntilThePreviewEnds() = runTest {
        val look = ActorTypeLook(ActorShape.CIRCLE, color = 0xFF112233, width = 50f, height = 50f)
        view.load(listOf(box("a", 0f, 0f), box("b", 100f, 0f)))
        val real = view.actorOf("b")
        view.load(view.entries, previews = mapOf(TYPE_ID to look))
        val preview = assertIs<PreviewActor>(view.actorOf("a"))
        assertEquals(SceneSize(SIZE.sceneUnit, SIZE.sceneUnit), preview.body.size)
        assertEquals("b", pickAt(100f, 0f), "previews are picked like the Actors they stand for")
        view.load(listOf(box("a", 0f, 0f), box("b", 300f, 0f)))
        assertIs<PreviewActor>(view.actorOf("b"), "a later load keeps the previews")
        view.load(view.entries, previews = mapOf(TYPE_ID to look.copy(shape = ActorShape.RECTANGLE)))
        assertNotSame(preview, view.actorOf("a"), "a changed look creates the previews again")
        view.load(view.entries, previews = emptyMap())
        assertIs<Box>(view.actorOf("a"))
        assertNotSame(real, view.actorOf("b"))
    }

    @Test
    fun aPreviewsSpriteIsReadAgainOnceItsFileChanges() = runTest {
        val directory = createTempDirectory().toFile()
        try {
            val file = File(directory, "ball.png").also { writeImage(it, width = 4) }
            val look = ActorTypeLook(ActorShape.CIRCLE, color = 0xFF112233, width = 50f, height = 50f, spriteFile = file)
            view.load(listOf(box("a", 0f, 0f)), previews = mapOf(TYPE_ID to look))
            assertEquals(4, previewSpriteWidthOf("a"))
            writeImage(file, width = 8)
            file.setLastModified(file.lastModified() + 10_000)
            view.load(listOf(box("a", 0f, 0f), box("b", 100f, 0f)))
            assertEquals(8, previewSpriteWidthOf("b"))
            assertEquals(8, previewSpriteWidthOf("a"), "the Actors already drawn from the older image are created again")
        } finally {
            directory.deleteRecursively()
        }
    }

    private fun writeImage(file: File, width: Int) = ImageIO.write(BufferedImage(width, 2, BufferedImage.TYPE_INT_ARGB), "png", file)

    private fun previewSpriteWidthOf(id: String) = assertIs<SpriteLook>(assertIs<PreviewActor>(view.actorOf(id)).look).texture?.width

    @Test
    fun aLoadCancelledAfterALookChangedLetsTheNextLoadDrawTheNewLook() = runTest {
        val look = ActorTypeLook(ActorShape.CIRCLE, color = 0xFF112233, width = 50f, height = 50f)
        val changedLook = look.copy(shape = ActorShape.RECTANGLE)
        view.load(listOf(box("a", 0f, 0f)), previews = mapOf(TYPE_ID to look))
        val before = view.actorOf("a")
        val cancelled = launch { view.load(view.entries, previews = mapOf(TYPE_ID to changedLook)) }
        runCurrent()
        cancelled.cancel()
        view.load(view.entries, previews = mapOf(TYPE_ID to changedLook))
        cancelled.join()
        assertNotSame(before, view.actorOf("a"))
    }

    @Test
    fun aLoadCancelledMidwayStopsCreatingAndDisposesWhatItCreatedBeforeItReturns() = runTest {
        view.load(listOf(box("a", 0f, 0f)))
        createdBoxes.clear()
        val isCreating = CountDownLatch(1)
        val mayFinish = CountDownLatch(1)
        onBoxCreated = {
            isCreating.countDown()
            mayFinish.await(TIMEOUT_IN_SECONDS, TimeUnit.SECONDS)
        }
        val cancelled = launch { view.load(listOf(box("a", 0f, 0f), box("b", 100f, 0f), box("c", 200f, 0f))) }
        runCurrent()
        try {
            assertTrue(isCreating.await(TIMEOUT_IN_SECONDS, TimeUnit.SECONDS))
            cancelled.cancel()
        } finally {
            mayFinish.countDown()
        }
        cancelled.join()
        assertEquals(listOf("a"), view.entries.map { it.id })
        val created = synchronized(createdBoxes) { createdBoxes.toList() }
        assertEquals(1, created.size, "nothing is created once the load is cancelled")
        assertEquals(0L, created.single().isDisposed.count, "disposed before the cancelled load returns, so before the next one starts")
    }

    @Test
    fun anActorOfATypeWithoutClassesYetIsDrawnFromItsLook() = runTest {
        val look = ActorTypeLook(ActorShape.RECTANGLE, color = 0xFF112233, width = 50f, height = 30f)
        view.load(listOf(SceneActorEntry("New", SceneDocument.blockBuiltState(10f, 20f, 50f, 30f), "n")), previews = mapOf("New" to look))
        assertEquals("n", pickAt(10f, 20f))
    }

    @Test
    fun actorsThatEqualEachOtherAreAllInTheSceneAndLeaveItOneByOne() = runTest {
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler) + BroadcastFrameClock()) { view.drawFrames() }
        val actorManager = view.kubriko.get<ActorManager>()
        val scene = listOf(equalBox("a", 0f), equalBox("b", 100f), equalBox("c", 200f))
        view.load(scene)
        actorManager.awaitProcessed()
        assertEquals(listOf(0f, 100f, 200f), actorManager.allActors.value.filterIsInstance<EqualBox>().map { it.body.position.x.raw })
        view.load(scene - scene[1])
        actorManager.awaitProcessed()
        assertEquals(listOf(0f, 200f), actorManager.allActors.value.filterIsInstance<EqualBox>().map { it.body.position.x.raw })
    }

    private fun pickAt(x: Float, y: Float) = view.actorIdAt(view.toScreen(SceneOffset(x.sceneUnit, y.sceneUnit)))

    private fun box(id: String, x: Float, y: Float) = SceneActorEntry(TYPE_ID, SceneDocument.blockBuiltState(x, y, SIZE, SIZE), id)

    private fun drawnBox(id: String, x: Float, size: Float = SIZE, layer: Int = 0, drawingOrder: Float = 0f) = SceneActorEntry(
        TYPE_ID,
        SceneDocument.withStateChanged(SceneDocument.blockBuiltState(x, 0f, size, size)) {
            JsonObject(it + ("layer" to JsonPrimitive(layer)) + ("drawingOrder" to JsonPrimitive(drawingOrder)))
        }!!,
        id,
    )

    private fun box(id: String, x: Float, y: Float, layer: Int?) = SceneActorEntry(
        TYPE_ID,
        SceneDocument.withStateChanged(SceneDocument.blockBuiltState(x, y, SIZE, SIZE)) { JsonObject(it + ("layer" to JsonPrimitive(layer))) }!!,
        id,
    )

    private fun equalBox(id: String, x: Float) = SceneActorEntry(
        TYPE_ID,
        SceneDocument.withStateChanged(SceneDocument.blockBuiltState(x, 0f, SIZE, SIZE)) { JsonObject(it + ("isEqual" to JsonPrimitive(true))) }!!,
        id,
    )

    private open class Box(position: SceneOffset, size: Float) : Editable<Box>, Disposable {
        override val body = BoxBody(initialPosition = position, initialSize = SceneSize(size.sceneUnit, size.sceneUnit))
        val isDisposed = CountDownLatch(1)

        init {
            createdBoxes += this
            onBoxCreated()
        }

        override fun dispose() = isDisposed.countDown()

        override fun save() = BoxState(SceneDocument.blockBuiltState(body.position.x.raw, body.position.y.raw, body.size.width.raw, body.size.height.raw))
    }

    private class LayeredBox(position: SceneOffset, size: Float, override val layerIndex: Int?) : Box(position, size), LayerAware

    private class DrawnBox(position: SceneOffset, size: Float, override val layerIndex: Int?, override val drawingOrder: Float) : Box(position, size), Visible {
        override fun DrawScope.draw() = Unit
    }

    private class EqualBox(position: SceneOffset, size: Float) : Box(position, size) {
        override fun equals(other: Any?) = other is EqualBox

        override fun hashCode() = 0
    }

    private class BoxState(private val json: String) : Serializable.State<Box> {
        override fun restore(): Box {
            val body = Json.parseToJsonElement(json).jsonObject.getValue("body").jsonObject
            val position = body.getValue("position").jsonObject
            val size = body["size"]?.jsonObject?.get("width")?.jsonPrimitive?.float ?: SIZE
            val layer = Json.parseToJsonElement(json).jsonObject["layer"]?.jsonPrimitive?.intOrNull
            val at = SceneOffset(position.getValue("x").jsonPrimitive.float.sceneUnit, position.getValue("y").jsonPrimitive.float.sceneUnit)
            val hasLayer = Json.parseToJsonElement(json).jsonObject.containsKey("layer")
            val drawingOrder = Json.parseToJsonElement(json).jsonObject["drawingOrder"]?.jsonPrimitive?.float
            return when {
                Json.parseToJsonElement(json).jsonObject.containsKey("isEqual") -> EqualBox(at, size)
                drawingOrder != null -> DrawnBox(at, size, layer ?: 0, drawingOrder)
                hasLayer -> LayeredBox(at, size, layer)
                else -> Box(at, size)
            }
        }

        override fun serialize() = json
    }

    private companion object {
        const val TYPE_ID = "Box"
        const val SIZE = 20f
        const val TIMEOUT_IN_SECONDS = 5L
        val createdBoxes: MutableList<Box> = Collections.synchronizedList(ArrayList())

        @Volatile
        var onBoxCreated: () -> Unit = {}
    }

    @Test
    fun anActorWhoseClassDoesntLinkIsToldFromOneThatThrew() = runTest {
        onBoxCreated = { throw NoSuchMethodError("launch") }
        view.load(listOf(box("unlinked", 0f, 0f)))
        onBoxCreated = { error("Broken.") }
        view.load(listOf(box("unlinked", 0f, 0f), box("threw", 100f, 0f), SceneActorEntry("Gone", "{}", "gone")))
        assertEquals(setOf("unlinked", "threw", "gone"), view.uncreatedIds)
        assertEquals(setOf("unlinked"), view.unlinkedIds, "what an earlier load found is kept for an Actor that didn't change")
        onBoxCreated = {}
        view.load(listOf(box("unlinked", 0f, 0f, layer = 1), box("threw", 100f, 0f)))
        assertEquals(setOf("threw"), view.uncreatedIds)
        assertEquals(emptySet(), view.unlinkedIds)
    }

    @Test
    fun actorsThatCouldntBeCreatedAreFoundByTheirIds() {
        val entries = listOf(SceneActorEntry("Ball", "{}", "a"), SceneActorEntry("Gone", "{}", "b"), SceneActorEntry("Ball", "{}", "c"))
        assertEquals(setOf("b"), uncreatedIdsOf(entries, listOf("actor", null, "actor")))
        assertEquals(setOf("c"), uncreatedIdsOf(entries, listOf("actor", "actor")))
        assertEquals(emptySet(), uncreatedIdsOf(emptyList(), emptyList()))
    }
}
