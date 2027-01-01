/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.pointerInput

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.input.pointer.PointerButtons
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.platform.LocalDensity
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.MetadataManager
import com.pandulapeter.kubriko.manager.StateManager
import com.pandulapeter.kubriko.manager.actorsOfType
import com.pandulapeter.kubriko.pointerInput.implementation.PressedPointer
import com.pandulapeter.kubriko.pointerInput.implementation.PressedPointers
import com.pandulapeter.kubriko.pointerInput.implementation.SyncStateFlow
import com.pandulapeter.kubriko.pointerInput.implementation.gestureDetector
import com.pandulapeter.kubriko.pointerInput.implementation.isMultiTouchEnabled
import com.pandulapeter.kubriko.pointerInput.implementation.pressedButtons
import com.pandulapeter.kubriko.pointerInput.implementation.setPointerPosition
import com.pandulapeter.kubriko.pointerInput.implementation.windowOuterPositionInPixels
import kotlinx.collections.immutable.PersistentMap
import kotlinx.collections.immutable.persistentMapOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.plus
import kotlin.concurrent.Volatile

internal class PointerInputManagerImpl(
    private val isActiveAboveViewport: Boolean,
    isLoggingEnabled: Boolean,
    instanceNameForLogging: String?,
) : PointerInputManager(isLoggingEnabled, instanceNameForLogging) {
    private val actorManager by manager<ActorManager>()
    private val metadataManager by manager<MetadataManager>()
    private val stateManager by manager<StateManager>()
    private val pointerInputAwareActors by autoInitializingLazy {
        actorManager.actorsOfType<PointerInputAware>()
    }
    internal val rootOffset = MutableStateFlow(Offset.Zero)
    internal val viewportOffset = MutableStateFlow(Offset.Zero)
    private val pressedPointers = PressedPointers()
    override val pressedPointerPositions by autoInitializingLazy {
        val combinedFlow = combine(
            pressedPointers.positions,
            rootOffset,
            viewportOffset,
        ) { unprocessed, rootOffset, viewportOffset ->
            resolvePressedPointerPositions(unprocessed, rootOffset, viewportOffset)
        }.stateIn(scope, SharingStarted.WhileSubscribed(), persistentMapOf())
        SyncStateFlow(combinedFlow) {
            resolvePressedPointerPositions(pressedPointers.currentPositions, rootOffset.value, viewportOffset.value)
        }
    }
    private val _hoveringPointerPosition = MutableStateFlow<Offset?>(null)
    override val hoveringPointerPosition by autoInitializingLazy {
        val combinedFlow = combine(
            _hoveringPointerPosition,
            rootOffset,
            viewportOffset,
        ) { rawPointerOffset, rootOffset, viewportOffset ->
            resolveHoveringPointerPosition(rawPointerOffset, rootOffset, viewportOffset)
        }.stateIn(scope, SharingStarted.WhileSubscribed(), null)
        SyncStateFlow(combinedFlow) {
            resolveHoveringPointerPosition(_hoveringPointerPosition.value, rootOffset.value, viewportOffset.value)
        }
    }

    @Volatile
    private var mouseId: PointerId? = null

    override fun onInitialize(kubriko: Kubriko) {
        stateManager.isFocused
            .filterNot { it }
            .onEach {
                pressedPointers.releaseAll().forEach { (id, pointer) ->
                    dispatchButtonReleases(id, pointer.position, pointer.buttons, PointerButtonSet.Empty)
                }
            }
            .launchIn(scope + Dispatchers.Main)
    }

    override fun onUpdate(deltaTimeInMilliseconds: Int) {
        pressedPointers.releasePostponed().forEach { (id, pointer) -> onPointerReleased(id, pointer, pointer.position) }
        val activePointers = pressedPointers.startTick()
        if (activePointers.isNotEmpty()) {
            // Indexed rather than with forEach, which would allocate an iterator on every tick a pointer is held.
            val actors = pointerInputAwareActors.value
            val positions = resolvePressedPointerPositions(activePointers, rootOffset.value, viewportOffset.value)
            for (index in actors.indices) {
                actors[index].handleActivePointers(positions)
            }
        }
        pressedPointers.finishTick()
    }

    /**
     * Compose synthesizes a cancellation as a release that repeats the pointer's previous position and
     * timestamp verbatim, with the up-transition already consumed. A real release is either unconsumed,
     * or consumed by a gesture detector - and those only ever consume actual position changes, so the
     * position check is what keeps an ordinary finger lift during a pinch from being read as a cancellation.
     */
    private val PointerInputChange.isCancellation
        get() = isConsumed && position == previousPosition && uptimeMillis == previousUptimeMillis

    /** Releases the pointer [id] at [position], or where it is without one. Does nothing if it isn't pressed. */
    private fun releasePressedPointer(id: PointerId, position: Offset? = null) {
        pressedPointers.release(id)?.let { onPointerReleased(id, it, position ?: it.position) }
    }

    private fun onPointerReleased(id: PointerId, pointer: PressedPointer, position: Offset) {
        dispatchButtonReleases(id, position, pointer.buttons, PointerButtonSet.Empty)
        if (mouseId == id) {
            _hoveringPointerPosition.value = position
        }
    }

    private fun handlePointerChange(change: PointerInputChange, eventType: PointerEventType, eventButtons: PointerButtons) {
        if (!isMultiTouchEnabled && change.id.value != 0L) return
        val id = change.id
        val wasPressed = pressedPointers[id] != null
        val isPressed = change.pressed
        when {
            !wasPressed && isPressed -> onPointerPressed(id, change.position, change.pressedButtons(eventButtons))
            wasPressed && !isPressed -> {
                if (change.isCancellation) {
                    pressedPointers.postponeRelease(id, CANCELLATION_GRACE_PERIOD_IN_TICKS)
                } else {
                    releasePressedPointer(id, change.position)
                }
            }

            wasPressed && isPressed -> {
                if (pressedPointers.keep(id)) {
                    onPressedButtonsChanged(id, change.position, change.pressedButtons(eventButtons))
                    onPressedPointerMoved(id, change.position)
                } else {
                    // A tick on another thread has just carried out its cancellation.
                    onPointerPressed(id, change.position, change.pressedButtons(eventButtons))
                }
            }

            eventType == PointerEventType.Move -> onHoveringPointerMoved(id, change.position)
            eventType == PointerEventType.Enter -> {
                if (stateManager.isFocused.value) {
                    pointerInputAwareActors.value.forEach { it.onPointerEnteringTheViewport() }
                }
            }

            eventType == PointerEventType.Exit -> {
                if (stateManager.isFocused.value) {
                    pointerInputAwareActors.value.forEach { it.onPointerLeavingTheViewport() }
                }
            }
        }
    }

    private fun onPointerPressed(id: PointerId, position: Offset, buttons: PointerButtonSet) {
        if (stateManager.isFocused.value) {
            pressedPointers.press(id, position, buttons)
            dispatchButtonPresses(id, position, PointerButtonSet.Empty, buttons)
            if (mouseId == id) {
                _hoveringPointerPosition.value = position
            }
        }
    }

    private fun onPressedPointerMoved(id: PointerId, position: Offset) {
        // A callback may have released the pointer meanwhile.
        if (stateManager.isFocused.value && pressedPointers.move(id, position)) {
            if (id == mouseId) {
                _hoveringPointerPosition.value = position
            }
            dispatchMove(id, position)
        }
    }

    /**
     * A move to where the hovering pointer already is changes nothing, so it is not reported: Compose sends one after
     * every layout pass, repeating the last position so that hover state follows content moving under the cursor.
     */
    private fun onHoveringPointerMoved(id: PointerId, position: Offset) {
        if (stateManager.isFocused.value) {
            val hoveringPosition = _hoveringPointerPosition.value
            if (mouseId == id && hoveringPosition != null && hoveringPosition == position) return
            mouseId = id
            _hoveringPointerPosition.value = position
            dispatchMove(id, position)
        }
    }

    private fun dispatchMove(id: PointerId, position: Offset) {
        val viewportPosition = position.toViewportPosition()
        pointerInputAwareActors.value.forEach { it.onPointerOffsetChanged(id, viewportPosition) }
    }

    /**
     * A button pressed while others are held is reported before one released at the same time, so the pointer never
     * appears to be released and pressed again in between.
     */
    private fun onPressedButtonsChanged(id: PointerId, position: Offset, buttons: PointerButtonSet) {
        val previousButtons = pressedPointers[id]?.buttons ?: return
        if (buttons == previousButtons || !stateManager.isFocused.value) return
        val allButtons = previousButtons + buttons
        if (!pressedPointers.setButtons(id, allButtons)) return
        dispatchButtonPresses(id, position, previousButtons, allButtons)
        // A callback may have released the pointer or some of its buttons meanwhile, which then stands.
        if (pressedPointers[id]?.buttons != allButtons || !pressedPointers.setButtons(id, buttons)) return
        dispatchButtonReleases(id, position, allButtons, buttons)
    }

    private fun dispatchButtonPresses(id: PointerId, position: Offset, from: PointerButtonSet, to: PointerButtonSet) {
        val viewportPosition = position.toViewportPosition()
        var buttons = from
        for (index in 0 until PointerButton.COUNT) {
            val button = PointerButton(index)
            if (button in to && button !in buttons) {
                buttons += button
                pointerInputAwareActors.value.forEach { it.onPointerPressed(id, viewportPosition, button, buttons) }
            }
        }
    }

    private fun dispatchButtonReleases(id: PointerId, position: Offset, from: PointerButtonSet, to: PointerButtonSet) {
        val viewportPosition = position.toViewportPosition()
        var buttons = from
        for (index in 0 until PointerButton.COUNT) {
            val button = PointerButton(index)
            if (button in buttons && button !in to) {
                buttons -= button
                pointerInputAwareActors.value.forEach { it.onPointerReleased(id, viewportPosition, button, buttons) }
            }
        }
    }

    override fun getPressedButtons(id: PointerId) = pressedPointers.getButtonsIncludingTapped(id)

    override fun pressPointer(id: PointerId, position: Offset, button: PointerButton) {
        val pointer = pressedPointers[id]
        if (pointer == null) {
            onPointerPressed(id, position.toRawPosition(), PointerButtonSet.of(button))
        } else {
            onPressedButtonsChanged(id, pointer.position, pointer.buttons + button)
        }
    }

    override fun movePointer(id: PointerId, position: Offset) {
        if (pressedPointers[id] != null) {
            onPressedPointerMoved(id, position.toRawPosition())
        } else {
            onHoveringPointerMoved(id, position.toRawPosition())
        }
    }

    /**
     * Where a position within the viewport is in the space the device's events arrive in, and the pointers are kept in: the
     * overlay's, while [isActiveAboveViewport] is on.
     */
    private fun Offset.toRawPosition() = if (isActiveAboveViewport) this + viewportOffset.value - rootOffset.value else this

    /** The reverse of [toRawPosition], for what a game is told. */
    private fun Offset.toViewportPosition(
        rootOffset: Offset = this@PointerInputManagerImpl.rootOffset.value,
        viewportOffset: Offset = this@PointerInputManagerImpl.viewportOffset.value,
    ) = if (isActiveAboveViewport && rootOffset != viewportOffset) this - viewportOffset + rootOffset else this

    override fun releasePointer(id: PointerId) = releasePressedPointer(id)

    override fun releasePointer(id: PointerId, button: PointerButton) {
        val pointer = pressedPointers[id] ?: return
        val buttons = pointer.buttons
        when {
            button !in buttons -> Unit
            buttons.isOnly(button) -> releasePointer(id)
            pressedPointers.setButtons(id, buttons - button) -> dispatchButtonReleases(id, pointer.position, buttons, buttons - button)
        }
    }

    /**
     * The last translation, kept as one object so a concurrent reader can never see a source map paired
     * with another call's offsets or result. Every .value read of the public flow resolves the positions,
     * and the collector transforms them again, so many actors polling one unchanged input would otherwise
     * each rebuild the same map.
     */
    private class ResolvedPointerPositions(
        val source: PersistentMap<PointerId, Offset>,
        val rootOffset: Offset,
        val viewportOffset: Offset,
        val positions: PersistentMap<PointerId, Offset>,
    )

    @Volatile
    private var lastResolvedPointerPositions: ResolvedPointerPositions? = null

    private fun resolvePressedPointerPositions(
        unprocessed: PersistentMap<PointerId, Offset>,
        rootOffset: Offset,
        viewportOffset: Offset,
    ): PersistentMap<PointerId, Offset> {
        // Without translation the source map is already the answer, and it is immutable.
        if (!isActiveAboveViewport || rootOffset == viewportOffset) return unprocessed
        val cached = lastResolvedPointerPositions
        if (cached != null &&
            cached.source === unprocessed &&
            cached.rootOffset == rootOffset &&
            cached.viewportOffset == viewportOffset
        ) {
            return cached.positions
        }
        val positions = unprocessed.builder().apply {
            unprocessed.forEach { (id, position) ->
                put(id, position.toViewportPosition(rootOffset, viewportOffset))
            }
        }.build()
        lastResolvedPointerPositions = ResolvedPointerPositions(unprocessed, rootOffset, viewportOffset, positions)
        return positions
    }

    private fun resolveHoveringPointerPosition(
        rawPointerOffset: Offset?,
        rootOffset: Offset,
        viewportOffset: Offset,
    ): Offset? = rawPointerOffset?.toViewportPosition(rootOffset, viewportOffset)

    @Volatile
    private var densityMultiplier = 1f

    /**
     * Where the window's content sits inside its frame, in pixels: the title bar and borders of a decorated window,
     * which the outer window position the cursor is moved relative to includes but [viewportOffset] does not.
     */
    @Volatile
    private var windowContentOffset = Offset.Zero

    override fun tryToMoveHoveringPointer(offset: Offset) = setPointerPosition(
        platform = metadataManager.platform,
        offset = offset + viewportOffset.value + windowContentOffset,
        densityMultiplier = densityMultiplier,
    )

    @Composable
    override fun processOverlayModifier(modifier: Modifier) = modifier.onGloballyPositioned { coordinates ->
        rootOffset.value = coordinates.positionInRoot()
    }.run {
        if (isActiveAboveViewport) then(pointerInputHandling) else this
    }

    @Composable
    override fun processModifier(modifier: Modifier, layerIndex: Int?, gameTime: State<Long>): Modifier {
        // Only on the layers' container, which spans exactly what every layer does: the container is on the path of
        // every event a layer's handler sees, so a handler on the layers as well would handle each event twice - a
        // press reported as a press and then again as a move, a wheel turn zooming twice.
        if (layerIndex != null) return modifier
        return modifier.onGloballyPositioned { coordinates ->
            val positionInRoot = coordinates.positionInRoot()
            viewportOffset.value = positionInRoot
            val positionOnScreen = coordinates.positionOnScreen()
            val windowOuterPosition = windowOuterPositionInPixels(densityMultiplier)
            if (positionOnScreen.isSpecified && windowOuterPosition.isSpecified) {
                windowContentOffset = positionOnScreen - positionInRoot - windowOuterPosition
            }
        }.run {
            if (isActiveAboveViewport) this else then(pointerInputHandling)
        }
    }

    @Composable
    override fun Composable(windowInsets: WindowInsets) {
        densityMultiplier = 1 / LocalDensity.current.density
    }

    /**
     * Built once, so that recomposing whatever carries it hands Compose the very same elements and leaves their handlers
     * running, where fresh lambdas would restart them and drop a gesture in progress.
     */
    private val pointerInputHandling: Modifier by lazy { Modifier.pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                val event = awaitPointerEvent()
                if (isInitialized.value) {
                    event.changes.forEach { change -> handlePointerChange(change, event.type, event.buttons) }
                }
            }
        }
    }.gestureDetector(
        onDragDetected = { dragAmount ->
            if (stateManager.isFocused.value) {
                pointerInputAwareActors.value.forEach { it.onPointerDrag(dragAmount) }
            }
        },
        onZoomDetected = { offset, factor ->
            if (stateManager.isFocused.value) {
                val position = offset.toViewportPosition()
                pointerInputAwareActors.value.forEach { it.onPointerZoom(position, factor) }
            }
        },
    ) }

    companion object {
        private const val CANCELLATION_GRACE_PERIOD_IN_TICKS = 2
    }
}
