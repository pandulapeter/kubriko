/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.scenes

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.pointer.AwaitPointerEventScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerKeyboardModifiers
import androidx.compose.ui.input.pointer.isAltPressed
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isPrimaryPressed
import androidx.compose.ui.input.pointer.isSecondaryPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubrikoCreator.sceneRuntime.ActorFrame
import com.pandulapeter.kubrikoCreator.sceneRuntime.FrameHandle
import com.pandulapeter.kubrikoCreator.sceneRuntime.SceneView
import com.pandulapeter.kubrikoCreator.scenes.SceneDocument

/**
 * What the Scene canvas does with the pointer: a press on a handle of the only selected Actor resizes or rotates it
 * (Shift keeping a corner's proportions, or turning in steps of [ROTATION_STEP_IN_DEGREES]); one on an Actor selects it
 * (with Ctrl or Cmd, adds it to the selection or takes it out), and dragging moves every selected Actor with it (both
 * snapping to the grid while [Callbacks.isSnapping] is on, or with Alt held while it is off, and landing on a tenth of a
 * scene unit otherwise); with Shift, a click adds the Actor under it to the selection or takes it out, and a drag,
 * wherever it starts, selects those its box touches too ([marquee]), so a big Actor underneath never gets in its way;
 * and dragging elsewhere (or with another button, or on an Actor that can't be moved) moves the camera, while a click on
 * empty space selects nothing, and a right-click asks for the menu. What changes the Scene is reported only when the pointer is let go.
 *
 * @param savedPositionOf Reads where an Actor saved as the given state is, which parses it.
 */
internal class SceneCanvasGestures(
    private val view: SceneView,
    private val focusRequester: FocusRequester,
    private val savedPositionOf: (state: String) -> Pair<Float, Float>? = SceneDocument::positionOf,
    private val callbacks: () -> Callbacks,
) {
    /**
     * What the gestures read and report, read again for every gesture so that each sees the latest.
     */
    class Callbacks(
        val selectedIds: List<String>,
        val canDrag: (actorId: String) -> Boolean,
        val handleMetrics: HandleMetrics,
        val grid: SceneGrid,
        val isSnapping: Boolean,
        val onSelectionChange: (List<String>) -> Unit,
        val onMove: (List<ActorMove>) -> Unit,
        val onTransform: (actorId: String, handle: FrameHandle, after: ActorFrame) -> Unit,
        val onDragged: () -> Unit,
        val onContextMenu: (position: Offset, actorId: String?) -> Unit,
    )

    /**
     * The box a drag with Shift selects the Actors in, in pixels, while it lasts.
     */
    var marquee by mutableStateOf<Rect?>(null)
        private set

    /**
     * Where the pointer is over the canvas, in pixels, while it is.
     */
    private var pointerPosition: Offset? = null

    val modifier: Modifier = Modifier.pointerInput(view) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                pointerPosition = if (event.type == PointerEventType.Exit) null else event.changes.first().position
            }
        }
    }.pointerInput(view) {
        awaitEachGesture {
            val press = awaitPointerEvent(PointerEventPass.Initial)
            val down = press.changes.firstOrNull { it.pressed && !it.previousPressed } ?: return@awaitEachGesture
            commitNudge()
            focusRequester.requestFocus()
            val current = callbacks()
            val isPrimary = press.buttons.isPrimaryPressed
            val isSecondary = press.buttons.isSecondaryPressed
            val handle = if (isPrimary) transformableHandleAt(current, down.position) else null
            when {
                handle != null -> transform(current, current.selectedIds.single(), handle, down)
                isPrimary -> pick(current, press.keyboardModifiers, down)
                else -> if (!pan(down) && isSecondary) current.onContextMenu(down.position, actorIdAt(down.position))
            }
        }
    }

    private fun actorIdAt(position: Offset) = view.actorIdAt(position)?.takeUnless(view::isBackground)

    private suspend fun AwaitPointerEventScope.pick(current: Callbacks, modifiers: PointerKeyboardModifiers, down: PointerInputChange) {
        val pickedId = actorIdAt(down.position)
        when {
            modifiers.isShiftPressed -> selectWithin(current, down, pickedId)
            pickedId == null -> if (!pan(down)) current.onSelectionChange(emptyList())
            modifiers.isCtrlPressed || modifiers.isMetaPressed -> {
                val toggled = if (pickedId in current.selectedIds) current.selectedIds - pickedId else current.selectedIds + pickedId
                current.onSelectionChange(toggled)
                if (pickedId in toggled) move(current, toggled, pickedId, down) else pan(down)
            }
            pickedId in current.selectedIds -> {
                if (!move(current, current.selectedIds, pickedId, down)) current.onSelectionChange(listOf(pickedId))
            }
            else -> {
                current.onSelectionChange(listOf(pickedId))
                move(current, listOf(pickedId), pickedId, down)
            }
        }
    }

    /**
     * Selects the Actors the box dragged from [down] touches too, or for a click, adds [tappedId] to the selection or takes
     * it out.
     */
    private suspend fun AwaitPointerEventScope.selectWithin(current: Callbacks, down: PointerInputChange, tappedId: String?) {
        val hasDragged = dragging(down.id, down.position) { change, _ -> marquee = Rect(down.position, change.position).normalized() }
        val box = marquee
        marquee = null
        if (!hasDragged || box == null) {
            if (tappedId != null) current.onSelectionChange(if (tappedId in current.selectedIds) current.selectedIds - tappedId else current.selectedIds + tappedId)
            return
        }
        val topLeft = toScene(box.topLeft)
        val bottomRight = toScene(box.bottomRight)
        current.onSelectionChange((current.selectedIds + view.actorIdsWithin(topLeft.x, topLeft.y, bottomRight.x, bottomRight.y)).distinct())
    }

    private fun Rect.normalized() = Rect(minOf(left, right), minOf(top, bottom), maxOf(left, right), maxOf(top, bottom))

    private fun transformableHandleAt(current: Callbacks, position: Offset): FrameHandle? {
        val selectedId = current.selectedIds.singleOrNull() ?: return null
        val frame = transformableFrameOf(selectedId, current) ?: return null
        return handleAt(frame, position, current.handleMetrics, ::toScreen)
    }

    /**
     * The frame of the Actor [actorId], if it can be resized and rotated: one that can be dragged, with a box that isn't
     * scaled to nothing.
     */
    fun transformableFrameOf(actorId: String, current: Callbacks = callbacks()): ActorFrame? = actorId
        .takeIf { !view.isBackground(it) && view.isPickable(it) && current.canDrag(it) }
        ?.let(view::frameOf)
        ?.takeIf { it.isInvertible }

    private suspend fun AwaitPointerEventScope.transform(current: Callbacks, actorId: String, handle: FrameHandle, down: PointerInputChange) {
        val body = view.actorOf(actorId)?.body as? BoxBody ?: return
        val start = ActorFrame.of(body)
        val from = toScene(down.position)
        var after = start
        val hasMoved = dragging(down.id, down.position) { change, modifiers ->
            val pointer = toScene(change.position)
            after = if (handle == FrameHandle.ROTATE) {
                start.rotated(from, pointer, ROTATION_STEP_IN_DEGREES.takeIf { modifiers.isShiftPressed })
            } else {
                start.resized(handle, pointer, keepsProportions = modifiers.isShiftPressed, snap = snapping(current, modifiers))
            }
            after.applyTo(body)
            current.onDragged()
        }
        if (hasMoved && after != start) current.onTransform(actorId, handle, after)
    }

    /**
     * Moves the Actors [actorIds] that can be moved along with [pressedId], which the pointer drags (and which alone snaps
     * to the grid, the others keeping their distance to it); whether the pointer dragged. A press on an Actor that can't
     * be moved pans instead.
     */
    private suspend fun AwaitPointerEventScope.move(current: Callbacks, actorIds: List<String>, pressedId: String, down: PointerInputChange): Boolean {
        val pressed = view.actorOf(pressedId)?.takeIf { current.canDrag(pressedId) } ?: return false.also { pan(down) }
        val moved = actorIds.filter { !view.isBackground(it) && view.isPickable(it) && current.canDrag(it) }.mapNotNull { id -> view.actorOf(id)?.let { id to it } }
        val starts = moved.map { (_, actor) -> actor.body.position }
        val pressedStart = pressed.body.position
        val hasMoved = dragging(down.id, down.position) { change, modifiers ->
            val target = pressedStart + (view.toScene(change.position) - view.toScene(down.position))
            val snapped = snapping(current, modifiers)(Offset(target.x.raw, target.y.raw))
            val delta = SceneOffset(snapped.x.sceneUnit, snapped.y.sceneUnit) - pressedStart
            moved.forEachIndexed { index, (_, actor) -> actor.body.position = starts[index] + delta }
            current.onDragged()
        }
        if (hasMoved) current.onMove(moved.map { (id, actor) -> ActorMove(id, actor.body.position.x.raw, actor.body.position.y.raw) })
        return hasMoved
    }

    /**
     * The Actors the arrow keys are moving, while a key is held, and how far, which [commitNudge] reports.
     */
    private var nudged: Nudge? = null

    /**
     * @param onMove Where the move is reported: the Scene's it started in, even if the canvas shows another by then.
     * @param grid The grid the first Actor steps along, which the others keep their distance to, or null while snapping
     * is off.
     */
    private class Nudge(val actorIds: List<String>, val onMove: (List<ActorMove>) -> Unit, val grid: SceneGrid?) {
        /**
         * Where the Scene as last loaded has each Actor that is still in it.
         */
        var starts: List<Pair<String, Pair<Float, Float>>> = emptyList()
        var dx = 0f
        var dy = 0f
    }

    /**
     * Moves the selected Actors that can be moved by [dx] and [dy] scene units at once, as an arrow key does, every
     * repeat of a held key moving them further (the first of them along the grid while snapping is on); whether it moved
     * any. They are reported only by [commitNudge], once the
     * key is let go, so holding one is one undo step.
     */
    fun nudge(dx: Float, dy: Float): Boolean {
        val current = callbacks()
        val nudge = nudged ?: current.selectedIds.filter { !view.isBackground(it) && view.isPickable(it) && current.canDrag(it) }.takeIf { it.isNotEmpty() }
            ?.let { ids -> Nudge(ids, current.onMove, current.grid.takeIf { current.isSnapping }).also { it.starts = startsOf(it) } } ?: return false
        nudge.dx += dx
        nudge.dy += dy
        nudged = nudge
        place(nudge)
        current.onDragged()
        return true
    }

    /**
     * Puts the Actors a held arrow key moves where it moved them again after the Scene was loaded again, which put them
     * where the Scene file says.
     */
    fun onLoaded() {
        nudged?.let {
            it.starts = startsOf(it)
            place(it)
            callbacks().onDragged()
        }
    }

    /**
     * Reports where the arrow keys moved the Actors, if they moved any since the last time; whether they did.
     */
    fun commitNudge(): Boolean {
        val nudge = nudged ?: return false
        nudged = null
        // The Scene may have been loaded again a moment ago, before onLoaded was told.
        nudge.starts = startsOf(nudge)
        val moves = movesOf(nudge)
        if (moves.isNotEmpty()) nudge.onMove(moves)
        return true
    }

    private fun startsOf(nudge: Nudge) = nudge.actorIds.mapNotNull { id -> view.entryOf(id)?.state?.let(savedPositionOf)?.let { id to it } }

    /**
     * Where [nudge] moves its Actors that are still in the Scene: from where the Scene file has them, as the reports go.
     */
    private fun movesOf(nudge: Nudge): List<ActorMove> {
        val (leadX, leadY) = nudge.starts.firstOrNull()?.second ?: return emptyList()
        val dx = nudge.grid?.let { it.stepped(leadX, nudge.dx) - leadX } ?: nudge.dx
        val dy = nudge.grid?.let { it.stepped(leadY, nudge.dy) - leadY } ?: nudge.dy
        return nudge.starts.map { (id, position) -> ActorMove(id, position.first + dx, position.second + dy) }
    }

    private fun place(nudge: Nudge) = movesOf(nudge).forEach { move -> view.actorOf(move.actorId)?.body?.position = SceneOffset(move.x.sceneUnit, move.y.sceneUnit) }

    /**
     * Rounds to [Callbacks.grid] while snapping is on, which Alt turns the other way while it is held, or otherwise to a
     * tenth of a scene unit.
     */
    private fun snapping(current: Callbacks, modifiers: PointerKeyboardModifiers): (Float) -> Float =
        if (current.isSnapping != modifiers.isAltPressed) current.grid::snap else ::roundedToTenth

    private operator fun ((Float) -> Float).invoke(point: Offset) = Offset(this(point.x), this(point.y))

    /**
     * Moves the camera with the pointer until it is let go; whether it dragged.
     */
    private suspend fun AwaitPointerEventScope.pan(down: PointerInputChange): Boolean {
        var lastPosition = down.position
        return dragging(down.id, down.position) { change, _ ->
            view.viewportManager.addToCameraPosition(lastPosition - change.position)
            lastPosition = change.position
        }
    }

    /**
     * Follows the pointer [pointerId] until it is let go, calling [onDrag] for each move once it went further than the
     * touch slop from [start]; whether it did.
     */
    private suspend fun AwaitPointerEventScope.dragging(pointerId: PointerId, start: Offset, onDrag: (PointerInputChange, PointerKeyboardModifiers) -> Unit): Boolean {
        var isDragging = false
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
            if (!change.pressed) break
            if (!isDragging && (change.position - start).getDistance() > viewConfiguration.touchSlop) isDragging = true
            if (isDragging) onDrag(change, event.keyboardModifiers)
            change.consume()
        }
        return isDragging
    }

    /**
     * Zooms around the pointer, while it is over the canvas, by how much a trackpad's pinch magnifies.
     */
    fun onPinch(magnification: Double) {
        pointerPosition?.let { zoomAt(it, 1f + magnification.toFloat()) }
    }

    /**
     * Zooms by [factor], keeping the point of the Scene at [screenOffset], in pixels, where it is on the screen.
     */
    fun zoomAt(screenOffset: Offset, factor: Float) {
        val before = view.toScene(screenOffset)
        view.viewportManager.multiplyScaleFactor(factor)
        val after = view.toScene(screenOffset)
        view.viewportManager.setCameraPosition(view.viewportManager.cameraPosition.value + before - after)
    }

    /**
     * Where [screenOffset], in pixels, is in the Scene, in scene units.
     */
    fun toScene(screenOffset: Offset): Offset = view.toScene(screenOffset).let { Offset(it.x.raw, it.y.raw) }

    /**
     * Where [scenePoint], in scene units, is on the screen.
     */
    fun toScreen(scenePoint: Offset): Offset = view.toScreen(SceneOffset(scenePoint.x.sceneUnit, scenePoint.y.sceneUnit))

    private companion object {
        const val ROTATION_STEP_IN_DEGREES = 15f
    }
}
