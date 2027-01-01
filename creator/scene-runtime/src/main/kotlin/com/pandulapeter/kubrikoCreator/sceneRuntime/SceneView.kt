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
import androidx.compose.ui.geometry.Offset
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.actor.traits.Disposable
import com.pandulapeter.kubriko.actor.traits.LayerAware
import com.pandulapeter.kubriko.actor.traits.Positionable
import com.pandulapeter.kubriko.actor.traits.Visible
import com.pandulapeter.kubriko.creator.CreatorEntryPoint
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.helpers.extensions.toSceneOffset
import com.pandulapeter.kubriko.keyboardInput.KeyboardInputManager
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.StateManager
import com.pandulapeter.kubriko.manager.ViewportManager
import com.pandulapeter.kubriko.pointerInput.PointerInputManager
import com.pandulapeter.kubriko.sceneEditor.Editable
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubrikoCreator.actors.codegen.ActorTypeCodeGenerator
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneMarkerCode
import com.pandulapeter.kubrikoCreator.actors.codegen.SceneSettingsCodeGenerator
import com.pandulapeter.kubrikoCreator.project.FileStamp
import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry
import com.pandulapeter.kubrikoCreator.scenes.ScenePatch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File

/**
 * A Scene drawn by the project's own Actor classes, in a Kubriko instance of Kubriko Creator's that never runs the game:
 * its Actors are created from the Scene's states as the game creates them, and are only ever moved while they are
 * dragged. Changes go through commands, which change the Scene, which is [load]ed again, changing only what changed.
 *
 * @param settlingGapsInMilliseconds How long after each other the Scene is drawn a few times more once nothing changes any
 *   more, for what follows a change without telling. Without any, it is drawn once for each change, which a test can count.
 */
public class SceneView(
    entryPoint: CreatorEntryPoint,
    settlingGapsInMilliseconds: List<Long> = SceneFrames.SETTLING_GAPS_IN_MILLISECONDS,
) {
    private val serializationManager = entryPoint.createSerializationManager()
    private val creation = SceneActorCreation(serializationManager)
    private val _layerFilter = MutableStateFlow(SceneLayerFilter())
    private val frames = SceneFrames(settlingGapsInMilliseconds)
    private val loadedSpriteCount = (entryPoint as? SpriteLoadingEntryPoint)?.loadedSpriteCount

    /**
     * The type IDs of the Actor types written by hand that the project's classes register.
     */
    public val handWrittenTypeIds: Set<String> = handWrittenTypeIdsOf(serializationManager)

    /**
     * Whether the project's classes have Markers, which only a project with generated code has.
     */
    public val hasMarkers: Boolean = SceneMarkerCode.NAME in serializationManager.registeredTypeIds

    /**
     * Which layers are hidden and locked, the editor's own choice.
     */
    public val layerFilter: StateFlow<SceneLayerFilter> = _layerFilter.asStateFlow()
    /**
     * The Kubriko instance the Scene's Actors are in, which the viewport shows.
     */
    public val kubriko: Kubriko = Kubriko.newInstance(
        ViewportManager.newInstance(
            aspectRatioMode = ViewportManager.AspectRatioMode.Dynamic,
            minimumScaleFactor = MINIMUM_SCALE_FACTOR,
            maximumScaleFactor = MAXIMUM_SCALE_FACTOR,
        ),
        StateManager.newInstance(shouldAutoStart = false),
        // Actor types may look these up, as they do in the game.
        KeyboardInputManager.newInstance(),
        PointerInputManager.newInstance(),
        serializationManager,
        *entryPoint.createCustomManagers().toTypedArray(),
        LayerFilterManager(_layerFilter),
        tickSource = frames.tickSource,
        instanceNameForLogging = "SceneView",
    )
    /**
     * The camera and the viewport's size.
     */
    public val viewportManager: ViewportManager = kubriko.get<ViewportManager>()
    private val actorManager = kubriko.get<ActorManager>()

    init {
        actorManager.add(SceneInputFrames(actorManager, frames::request))
    }

    /**
     * Draws the Scene on the calling coroutine's frame clock while its viewport is shown: at first, and then on the frame
     * after each change (to the camera, the zoom, the viewport's size, the Actors, or the layer filter, a sprite that
     * finished loading, input its Actors hear about, or a [requestFrame]), whether or not Creator has the focus, and
     * otherwise not at all.
     */
    public suspend fun drawFrames(): Unit = frames.run(
        listOfNotNull(viewportManager.cameraPosition, viewportManager.rawScaleFactor, viewportManager.size, actorManager.allActors, _loadRevision, _layerFilter, loadedSpriteCount),
    )

    /**
     * Has the Scene drawn on the next frame, which whatever changes an Actor itself, such as a drag, has to ask for.
     */
    public fun requestFrame(): Unit = frames.request()

    /**
     * Returns once the Scene is about to be drawn as it is now, which is only while [drawFrames] runs.
     */
    public suspend fun awaitFrame(): Unit = frames.awaitNext()

    /**
     * The Scene's entries, and the Actors created from them at the same indices (null where a state can't be read).
     */
    public var entries: List<SceneActorEntry> = emptyList()
        private set
    /**
     * The Actors created from [entries], at the same indices (null where a state can't be read).
     */
    public var actors: List<Editable<*>?> = emptyList()
        private set
    private var indicesById: Map<String, Int> = emptyMap()

    /**
     * Where each of [actors] is in the order Kubriko draws them (the order they were added in), increasing with it.
     */
    private var drawnRanks = IntArray(0)
    private var nextDrawnRank = 0

    /**
     * Held by [load] from working out what changed until it is shown, so loads never interleave.
     */
    private val loading = Mutex()

    /**
     * The IDs of the Actors that couldn't be created from their states (of a type whose class is gone, for example),
     * which are neither drawn nor selectable on the canvas.
     */
    public val uncreatedIds: Set<String> get() = creation.uncreatedIds

    /**
     * Those of [uncreatedIds] whose classes didn't link against what they run next to, rather than being gone or throwing:
     * compiled against a newer library than Creator's ([SceneEditingState.Open.newerLibraries]), or from older sources
     * than the classes they use.
     */
    public val unlinkedIds: Set<String> get() = creation.unlinkedIds

    /**
     * The looks of the Actor types whose Actors are drawn by Creator ([PreviewActor]) until their classes are compiled.
     */
    private var previews: Map<String, ActorTypeLook> = emptyMap()

    /**
     * The files of the previews' sprites as the last load saw them.
     */
    private var previewSpriteStamps: Map<File, FileStamp> = emptyMap()

    /**
     * The Actors' bounds for picking, built again on the first pick after a change that added, removed, or reordered
     * Actors, and updated in place for one that only moved or changed some.
     */
    private val boundsGrid = SceneBoundsGrid()
    private var isBoundsGridOutdated = true

    /**
     * The layers of the Actors drawn in the Scene, increasing, null (Actors without a layer) first.
     */
    public var layerIndices: List<Int?> = emptyList()
        private set

    private var markerIndices = IntArray(0)

    private val _loadRevision = MutableStateFlow(0)

    /**
     * Changes every time the Actors are created again, for what shows them.
     */
    public val loadRevision: StateFlow<Int> = _loadRevision.asStateFlow()

    /**
     * Shows the Scene's [next] Actors, its new and changed ones created off the main thread. Only what changed
     * since the last [load] changes in the Kubriko instance ([ScenePatch]): a moved Actor is moved, a changed one is
     * created again, and the rest stay, apart from those from where their order changed on, which are created again in
     * the new order. Kubriko draws Actors of the same layer and drawing order in the order they were added, so the ones
     * after a created Actor in the Scene that share its layer and drawing order are created again too, keeping it in its
     * place among them rather than drawn over them. The Actors of the
     * types in [previews] (the last load's if null) are drawn from those looks instead of their classes, and are created
     * again when their type's look or its sprite's file changes. Loads run one at a time, and one cancelled disposes what it created before
     * it returns, so the next waits for that rather than creating Actors while they are disposed. The Actors a load
     * replaces or removes are disposed by `ActorManager` on its own thread, as in the game, so the project's code may
     * still be disposing those while the next load creates others; only an engine change could order that, which the
     * editor doesn't make for its own sake.
     */
    public suspend fun load(next: List<SceneActorEntry>, previews: Map<String, ActorTypeLook>? = null): Unit = loading.withLock {
        creation.startLoad()
        val nextPreviews = previews ?: this.previews
        val spriteStamps = spriteStampsOf(nextPreviews)
        val patch = ScenePatch.between(entries, next, drawnRanks) { entry ->
            val look = nextPreviews[entry.typeId]
            this.previews[entry.typeId] != look || look?.spriteFile?.let { spriteStamps[it] != previewSpriteStamps[it] } == true
        }
        apply(patch, next, nextPreviews, spriteStamps)
        indicesById = entries.withIndex().associate { (index, entry) -> entry.id to index }
        creation.finishLoad(entries, actors)
        markerIndices = entries.indices.filter { entries[it].typeId == SceneMarkerCode.NAME }.toIntArray()
        layerIndices = actors.mapNotNull { actor -> actor?.takeUnless(::isSceneValues) as? LayerAware }.map { it.layerIndex }.distinct().sortedWith(nullsFirst(naturalOrder()))
        _loadRevision.update { it + 1 }
    }

    private suspend fun spriteStampsOf(previews: Map<String, ActorTypeLook>): Map<File, FileStamp> {
        val files = previews.values.mapNotNullTo(HashSet()) { it.spriteFile }
        return if (files.isEmpty()) emptyMap() else withContext(Dispatchers.IO) { files.associateWith { FileStamp(length = it.length(), lastModified = it.lastModified()) } }
    }

    private suspend fun apply(patch: ScenePatch, next: List<SceneActorEntry>, previews: Map<String, ActorTypeLook>, spriteStamps: Map<File, FileStamp>) {
        val createdGroups = HashSet<DrawingGroup>()
        val created = createEachDisposingIfCancelled(
            dispatcher = Dispatchers.Default,
            count = next.size,
            create = { index ->
                val action = patch.actions[index]
                val isDrawnAfterACreatedOne = action is ScenePatch.Action.Kept && actors[action.previousIndex]?.let(::drawingGroupOf) in createdGroups
                if (action is ScenePatch.Action.Kept && !isDrawnAfterACreatedOne) {
                    null
                } else {
                    creation.create(next[index], previews, spriteStamps)?.also { actor -> drawingGroupOf(actor)?.let(createdGroups::add) }
                }
            },
            dispose = { (it as? Disposable)?.dispose() },
        )
        this.previews = previews
        previewSpriteStamps = spriteStamps
        val removed = ArrayList<Actor>()
        val added = ArrayList<Actor>()
        val nextDrawnRanks = IntArray(next.size)
        val nextActors = next.indices.map { index ->
            when (val action = patch.actions[index]) {
                is ScenePatch.Action.Kept -> created[index]?.let { recreated ->
                    actors[action.previousIndex]?.let(removed::add)
                    nextDrawnRanks[index] = nextDrawnRank++
                    recreated.also(added::add)
                } ?: run {
                    nextDrawnRanks[index] = drawnRanks[action.previousIndex]
                    actors[action.previousIndex]?.also { if (action is ScenePatch.Action.Move) it.body.position = SceneOffset(action.x.sceneUnit, action.y.sceneUnit) }
                }
                is ScenePatch.Action.Replace -> {
                    actors[action.previousIndex]?.let(removed::add)
                    nextDrawnRanks[index] = nextDrawnRank++
                    created[index]?.also(added::add)
                }
                ScenePatch.Action.Add -> {
                    nextDrawnRanks[index] = nextDrawnRank++
                    created[index]?.also(added::add)
                }
            }
        }
        patch.removedIndices.forEach { index -> actors[index]?.let(removed::add) }
        entries = next
        actors = nextActors
        drawnRanks = nextDrawnRanks
        if (patch.removedIndices.isNotEmpty() || patch.hasNewIndices) {
            isBoundsGridOutdated = true
        } else if (!isBoundsGridOutdated) {
            patch.actions.forEachIndexed { index, action -> if (action !is ScenePatch.Action.Keep || created[index] != null) boundsGrid.update(index, boundsAt(index)) }
        }
        if (removed.isNotEmpty()) actorManager.remove(removed)
        if (added.isNotEmpty()) actorManager.addAllowingEquals(added)
    }

    /**
     * Hides and locks the layers [filter] says.
     */
    public fun setLayerFilter(filter: SceneLayerFilter) {
        _layerFilter.value = filter
    }

    /**
     * The ID of the Actor drawn on top at [screenOffset], in the viewport's pixels, of those the layer filter lets be picked: a
     * Marker first, within [MARKER_PICK_RADIUS] pixels whatever the zoom, since the editor draws it on top at one size.
     */
    public fun actorIdAt(screenOffset: Offset): String? {
        markerIdAt(screenOffset)?.let { return it }
        val position = toScene(screenOffset)
        val point = Offset(position.x.raw, position.y.raw)
        return currentBoundsGrid().pick(point.x, point.y) { isPickable(it) && turnedFrameAt(it.index)?.contains(point) != false }?.let { entries[it].id }
    }

    /**
     * The box of the Actor at [index] if it is turned, which leaves the corners of its bounds empty, so that being in its
     * bounds isn't being where it is; null for one that fills its bounds.
     */
    private fun turnedFrameAt(index: Int): ActorFrame? {
        val body = actors[index]?.body as? BoxBody ?: return null
        return if (body.rotation.normalized == 0f) null else ActorFrame.of(body).takeIf { it.isInvertible }
    }

    private fun markerIdAt(screenOffset: Offset): String? {
        val markerIndices = markerIndices
        for (position in markerIndices.indices.reversed()) {
            val index = markerIndices[position]
            val marker = actors[index] as? Positionable ?: continue
            if ((toScreen(marker.body.position) - screenOffset).getDistance() <= MARKER_PICK_RADIUS) return entries[index].id
        }
        return null
    }

    /**
     * Whether the Actor [id] is a Marker, which draws nothing, so the editor draws it.
     */
    public fun isMarker(id: String): Boolean = entryOf(id)?.typeId == SceneMarkerCode.NAME

    /**
     * Whether the layer filter lets the Actor [id] be picked, moved, and changed on the canvas: one that isn't drawn
     * (what a Scene gives a Manager type) always is.
     */
    public fun isPickable(id: String): Boolean = boundsOf(id)?.let(::isPickable) ?: true

    private fun isPickable(bounds: SceneHitTest.Bounds) = !bounds.isLayered || _layerFilter.value.isPickable(bounds.layerIndex.takeUnless { it == Int.MIN_VALUE })

    /**
     * The IDs of the Actors drawn at least partly inside the rectangle from ([left], [top]) to ([right], [bottom]), in
     * scene units, in the Scene's order, without the Scene settings and those the layer filter doesn't let be picked.
     */
    public fun actorIdsWithin(left: Float, top: Float, right: Float, bottom: Float): List<String> = currentBoundsGrid().all()
        .filter { !it.isBackground && isPickable(it) && it.left <= right && it.right >= left && it.top <= bottom && it.bottom >= top }
        .filter { turnedFrameAt(it.index)?.intersects(left, top, right, bottom) != false }
        .sortedBy { it.index }
        .map { entries[it.index].id }

    /**
     * The IDs of the Actors drawn in the Scene, in its order, without the Scene settings, what it gives Manager types, and
     * those the layer filter doesn't let be picked.
     */
    public fun drawnActorIds(): List<String> = entries.indices.filter { index -> boundsAt(index)?.let { !it.isBackground && isPickable(it) } == true }.map { entries[it].id }

    private fun currentBoundsGrid() = boundsGrid.also {
        if (isBoundsGridOutdated) {
            it.rebuild(actors.indices.mapNotNull(::boundsAt), actors.size)
            isBoundsGridOutdated = false
        }
    }

    /**
     * The Scene's entry of the Actor [id], if it has one.
     */
    public fun entryOf(id: String): SceneActorEntry? = indicesById[id]?.let(entries::get)

    /**
     * The Actor created for the entry [id], if it could be created.
     */
    public fun actorOf(id: String): Editable<*>? = indicesById[id]?.let(actors::get)

    /**
     * Whether the Actor [id] is the Scene settings, which fill the Scene's bounds behind everything else.
     */
    public fun isBackground(id: String): Boolean = entryOf(id)?.typeId == SceneSettingsCodeGenerator.SETTINGS_NAME

    /**
     * Where the Actor [id] is drawn, in Scene units, if it is.
     */
    public fun boundsOf(id: String): SceneHitTest.Bounds? = indicesById[id]?.let(::boundsAt)

    /**
     * Where the box of the Actor [id] is, following its rotation and scale, if it was created with a box and isn't what
     * the Scene gives a Manager type, which is nowhere in the Scene.
     */
    public fun frameOf(id: String): ActorFrame? = indicesById[id]?.let(actors::get)?.takeUnless(::isSceneValues)?.let { (it.body as? BoxBody)?.let(ActorFrame::of) }

    private fun boundsAt(index: Int) = actors.getOrNull(index)?.takeUnless(::isSceneValues)
        ?.let { boundsOf(index, it, entries[index].typeId == SceneSettingsCodeGenerator.SETTINGS_NAME, drawnRanks[index]) }

    /**
     * Moves and zooms the camera to show the Scene's bounds, or without Scene settings, every Actor.
     */
    public fun zoomToFit() {
        val size = viewportManager.size.value
        val framing = SceneFraming.fit(currentBoundsGrid().all(), size.width, size.height) ?: return
        viewportManager.setCameraPosition(SceneOffset(framing.centerX.sceneUnit, framing.centerY.sceneUnit))
        // The aspect ratio mode may scale the factor that is set further, which the target has to make up for.
        val adjustment = viewportManager.scaleFactor.value.horizontal / viewportManager.rawScaleFactor.value.horizontal
        viewportManager.setScaleFactor(framing.scaleFactor / adjustment)
    }

    /**
     * Moves the camera to the middle of the Actor [id], keeping the zoom.
     */
    public fun centerOn(id: String) {
        val bounds = boundsOf(id) ?: return
        viewportManager.setCameraPosition(SceneOffset(((bounds.left + bounds.right) / 2).sceneUnit, ((bounds.top + bounds.bottom) / 2).sceneUnit))
    }

    /**
     * Where the camera looks and how far it is zoomed, which a view replacing this one takes over.
     */
    public var camera: SceneCamera
        get() = SceneCamera(viewportManager.cameraPosition.value, viewportManager.rawScaleFactor.value.horizontal)
        set(value) {
            viewportManager.setCameraPosition(value.position)
            viewportManager.setScaleFactor(value.scaleFactor)
        }

    /**
     * Where [screenOffset], in pixels in the viewport, is in the Scene.
     */
    public fun toScene(screenOffset: Offset): SceneOffset = screenOffset.toSceneOffset(viewportManager)

    /**
     * Where [position] is in the viewport, in pixels: the inverse of [toScene], worked out from the camera, since far from
     * the origin the points two neighbouring pixels show are too close together to tell the zoom from.
     */
    public fun toScreen(position: SceneOffset): Offset {
        val size = viewportManager.size.value
        val scale = viewportManager.scaleFactor.value
        val fromCamera = position - viewportManager.cameraPosition.value
        return Offset(fromCamera.x.raw * scale.horizontal + size.width / 2, fromCamera.y.raw * scale.vertical + size.height / 2)
    }

    /**
     * Disposes the Kubriko instance, with every Actor in it.
     */
    public fun dispose(): Unit = kubriko.dispose()

    /**
     * The layer and drawing order of [actor], within which Kubriko draws Actors in the order they were added, or null
     * for one that isn't drawn.
     */
    private fun drawingGroupOf(actor: Editable<*>): DrawingGroup? = (actor as? Visible)?.let { DrawingGroup(it.layerIndex, it.drawingOrder + 0f) }

    internal companion object {
        private const val MINIMUM_SCALE_FACTOR = 0.1f
        private const val MAXIMUM_SCALE_FACTOR = 10f

        /**
         * The rectangle [actor] covers, or for one without a size, a small square around its position.
         */
        public fun boundsOf(index: Int, actor: Editable<*>, isBackground: Boolean = false, drawnRank: Int = index): SceneHitTest.Bounds {
            val body = actor.body
            val drawingOrder = (actor as? Visible)?.drawingOrder ?: 0f
            val layerIndex = if (actor is LayerAware) actor.layerIndex ?: Int.MIN_VALUE else 0
            return if (body is BoxBody) {
                val box = body.axisAlignedBoundingBox
                SceneHitTest.Bounds(index, box.min.x.raw, box.min.y.raw, box.max.x.raw, box.max.y.raw, drawingOrder, isBackground, layerIndex, drawnRank, actor is LayerAware)
            } else {
                val (x, y) = body.position.x.raw to body.position.y.raw
                SceneHitTest.Bounds(index, x - POINT_SIZE, y - POINT_SIZE, x + POINT_SIZE, y + POINT_SIZE, drawingOrder, isBackground, layerIndex, drawnRank, actor is LayerAware)
            }
        }

        private const val POINT_SIZE = 8f

        /**
         * How far from a Marker, in the viewport's pixels, a click picks it.
         */
        public const val MARKER_PICK_RADIUS: Float = 12f
        /**
         * Whether [actor] holds the values its Scene gives a Manager type, which is nowhere in the Scene, so it is neither
         * drawn, hit, nor framed: the only classes generated inside the registry of Actor types are those
         * (`ManagerSceneValuesCode`).
         */
        internal fun isSceneValues(actor: Editable<*>) = sceneValuesClasses.get(actor.javaClass)

        /**
         * Asked for every Actor on each pick and redraw, and looking up a class's enclosing one is reflection, so the
         * answer is kept with the class, which doesn't keep a project's class loader from being released.
         */
        private val sceneValuesClasses = object : ClassValue<Boolean>() {
            override fun computeValue(type: Class<*>) = type.enclosingClass?.simpleName == ActorTypeCodeGenerator.REGISTRY_NAME
        }
    }
}

/**
 * Actors drawn in the order they were added among each other: those of one layer and drawing order.
 */
private data class DrawingGroup(val layerIndex: Int?, val drawingOrder: Float)
