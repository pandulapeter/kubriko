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
import com.pandulapeter.kubriko.pointerInput.implementation.HeldPointerButtons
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
import kotlinx.coroutines.flow.update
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
    private val _pressedPointerPositions = MutableStateFlow(persistentMapOf<PointerId, Offset>())
    /**
     * Move-driven position updates land here (plain, in-place mutated map) instead of going straight
     * into the persistent _pressedPointerPositions map, which would otherwise pay a structural-sharing
     * put on every raw pointer move event; onUpdate() flushes this once per tick instead.
     */
    private val pendingPositionUpdates = mutableMapOf<PointerId, Offset>()
    override val pressedPointerPositions by autoInitializingLazy {
        val combinedFlow = combine(
            _pressedPointerPositions,
            rootOffset,
            viewportOffset,
        ) { unprocessed, rootOffset, viewportOffset ->
            resolvePressedPointerPositions(unprocessed, rootOffset, viewportOffset)
        }.stateIn(scope, SharingStarted.WhileSubscribed(), persistentMapOf())
        SyncStateFlow(combinedFlow) {
            resolvePressedPointerPositions(_pressedPointerPositions.value, rootOffset.value, viewportOffset.value)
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
    private var mouseId: PointerId? = null
    /**
     * Pointers pressed since the previous tick. Discrete onPointerPressed/onPointerReleased callbacks
     * fire off-tick and are never lost, but a pointer tapped and released entirely between two ticks
     * (common at low frame rates) would otherwise never appear in the per-tick handleActivePointers map.
     * This latch surfaces such a pointer for exactly one tick. Cleared at the end of every onUpdate.
     */
    private val pointersPressedSinceLastTick = mutableMapOf<PointerId, Offset>()
    /**
     * Compose signals a cancellation by synthesizing an event in which every held pointer is reported as
     * released with the up-transition already consumed - indistinguishable from a real finger lift, and
     * typically followed at once by the still-down pointers arriving again as brand new presses. Releasing
     * on such an event must therefore be deferred (this map holds the remaining ticks per pointer): a
     * pointer that comes back resumes as a regular move, and only one that never does is truly released.
     */
    private val pointersPendingCancellation = mutableMapOf<PointerId, Int>()
    private val heldButtons = HeldPointerButtons()

    override fun onInitialize(kubriko: Kubriko) {
        stateManager.isFocused
            .filterNot { it }
            .onEach {
                val heldPointers = _pressedPointerPositions.value
                val buttonsOfHeldPointers = heldButtons.releaseAll()
                _pressedPointerPositions.update { persistentMapOf() }
                pendingPositionUpdates.clear()
                pointersPressedSinceLastTick.clear()
                pointersPendingCancellation.clear()
                heldPointers.forEach { (id, position) ->
                    val buttons = buttonsOfHeldPointers[id] ?: PointerButtonSet.of(PointerButton.Primary)
                    dispatchButtonReleases(id, position, buttons, PointerButtonSet.Empty)
                }
            }
            .launchIn(scope + Dispatchers.Main)
    }

    override fun onUpdate(deltaTimeInMilliseconds: Int) {
        if (pendingPositionUpdates.isNotEmpty()) {
            _pressedPointerPositions.update { it.puttingAll(pendingPositionUpdates) }
            pendingPositionUpdates.clear()
        }
        if (pointersPendingCancellation.isNotEmpty()) {
            val iterator = pointersPendingCancellation.iterator()
            while (iterator.hasNext()) {
                val entry = iterator.next()
                if (entry.value > 1) {
                    entry.setValue(entry.value - 1)
                } else {
                    // The key has to be read before the removal: on Kotlin/Native an entry is invalidated
                    // (and throws) as soon as the map behind its iterator is structurally modified.
                    val id = entry.key
                    iterator.remove()
                    releasePointer(id, _pressedPointerPositions.value[id] ?: Offset.Zero)
                }
            }
        }
        val pressed = _pressedPointerPositions.value
        val activePointers = if (pointersPressedSinceLastTick.isEmpty()) {
            pressed
        } else {
            // Add back pointers tapped (pressed and released) between two ticks, at their press position,
            // unless they are already held. Allocates a map only on this rare path.
            pressed.builder().apply {
                pointersPressedSinceLastTick.forEach { (id, offset) ->
                    if (!containsKey(id)) {
                        put(id, offset)
                    }
                }
            }.build()
        }
        if (activePointers.isNotEmpty()) {
            // Indexed rather than with forEach, which would allocate an iterator on every tick a pointer is held.
            val actors = pointerInputAwareActors.value
            for (index in actors.indices) {
                actors[index].handleActivePointers(activePointers)
            }
        }
        pointersPressedSinceLastTick.clear()
        heldButtons.onTick()
    }

    /**
     * Compose synthesizes a cancellation as a release that repeats the pointer's previous position and
     * timestamp verbatim, with the up-transition already consumed. A real release is either unconsumed,
     * or consumed by a gesture detector - and those only ever consume actual position changes, so the
     * position check is what keeps an ordinary finger lift during a pinch from being read as a cancellation.
     */
    private val PointerInputChange.isCancellation
        get() = isConsumed && position == previousPosition && uptimeMillis == previousUptimeMillis

    private fun releasePointer(id: PointerId, position: Offset) {
        _pressedPointerPositions.update { it.removing(id) }
        // Drop a pending move for this id: it just got released, and flushing
        // it afterwards would resurrect it in _pressedPointerPositions.
        pendingPositionUpdates.remove(id)
        dispatchButtonReleases(id, position, heldButtons.release(id), PointerButtonSet.Empty)
        if (mouseId == id) {
            _hoveringPointerPosition.value = position
        }
    }

    private fun handlePointerChange(change: PointerInputChange, eventType: PointerEventType, eventButtons: PointerButtons) {
        if (!isMultiTouchEnabled && change.id.value != 0L) return
        val id = change.id
        val wasPressed = _pressedPointerPositions.value.containsKey(id)
        val isPressed = change.pressed
        when {
            !wasPressed && isPressed -> onPointerPressed(id, change.position, change.pressedButtons(eventButtons))
            wasPressed && !isPressed -> {
                if (change.isCancellation) {
                    pointersPendingCancellation[id] = CANCELLATION_GRACE_PERIOD_IN_TICKS
                } else {
                    pointersPendingCancellation.remove(id)
                    releasePointer(id, change.position)
                }
            }

            wasPressed && isPressed -> {
                onPressedButtonsChanged(id, change.position, change.pressedButtons(eventButtons))
                // A callback may have released the pointer meanwhile.
                if (_pressedPointerPositions.value.containsKey(id)) onPressedPointerMoved(id, change.position)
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
            _pressedPointerPositions.update { it.putting(id, position) }
            pointersPressedSinceLastTick[id] = position
            heldButtons.press(id, buttons)
            dispatchButtonPresses(id, position, PointerButtonSet.Empty, buttons)
            if (mouseId == id) {
                _hoveringPointerPosition.value = position
            }
        }
    }

    private fun onPressedPointerMoved(id: PointerId, position: Offset) {
        if (stateManager.isFocused.value) {
            pointersPendingCancellation.remove(id)
            pendingPositionUpdates[id] = position
            if (id == mouseId) {
                _hoveringPointerPosition.value = position
            }
            pointerInputAwareActors.value.forEach { it.onPointerOffsetChanged(id, position) }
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
            pointerInputAwareActors.value.forEach { it.onPointerOffsetChanged(id, position) }
        }
    }

    /**
     * A button pressed while others are held is reported before one released at the same time, so the pointer never
     * appears to be released and pressed again in between.
     */
    private fun onPressedButtonsChanged(id: PointerId, position: Offset, buttons: PointerButtonSet) {
        val previousButtons = heldButtons[id]
        if (buttons == previousButtons || !stateManager.isFocused.value) return
        val allButtons = previousButtons + buttons
        heldButtons.press(id, allButtons)
        dispatchButtonPresses(id, position, previousButtons, allButtons)
        // A callback may have released the pointer or some of its buttons meanwhile, which then stands.
        if (heldButtons[id] != allButtons) return
        heldButtons.keepOnly(id, buttons)
        dispatchButtonReleases(id, position, allButtons, buttons)
    }

    private fun dispatchButtonPresses(id: PointerId, position: Offset, from: PointerButtonSet, to: PointerButtonSet) {
        var buttons = from
        for (index in 0 until PointerButton.COUNT) {
            val button = PointerButton(index)
            if (button in to && button !in buttons) {
                buttons += button
                pointerInputAwareActors.value.forEach { it.onPointerPressed(id, position, button, buttons) }
            }
        }
    }

    private fun dispatchButtonReleases(id: PointerId, position: Offset, from: PointerButtonSet, to: PointerButtonSet) {
        var buttons = from
        for (index in 0 until PointerButton.COUNT) {
            val button = PointerButton(index)
            if (button in buttons && button !in to) {
                buttons -= button
                pointerInputAwareActors.value.forEach { it.onPointerReleased(id, position, button, buttons) }
            }
        }
    }

    override fun getPressedButtons(id: PointerId) = heldButtons.getIncludingTapped(id)

    override fun pressPointer(id: PointerId, position: Offset, button: PointerButton) {
        val heldPosition = pendingPositionUpdates[id] ?: _pressedPointerPositions.value[id]
        if (heldPosition == null) {
            onPointerPressed(id, position.toRawPosition(), PointerButtonSet.of(button))
        } else {
            onPressedButtonsChanged(id, heldPosition, heldButtons[id] + button)
        }
    }

    override fun movePointer(id: PointerId, position: Offset) {
        if (_pressedPointerPositions.value.containsKey(id)) {
            onPressedPointerMoved(id, position.toRawPosition())
        } else {
            onHoveringPointerMoved(id, position.toRawPosition())
        }
    }

    /**
     * Where a position within the viewport is in the space the device's events arrive in: the overlay's, which the
     * public flows translate back, while [isActiveAboveViewport] is on.
     */
    private fun Offset.toRawPosition() = if (isActiveAboveViewport) this + viewportOffset.value - rootOffset.value else this

    override fun releasePointer(id: PointerId) {
        val position = pendingPositionUpdates[id] ?: _pressedPointerPositions.value[id] ?: return
        pointersPendingCancellation.remove(id)
        releasePointer(id, position)
    }

    override fun releasePointer(id: PointerId, button: PointerButton) {
        val position = pendingPositionUpdates[id] ?: _pressedPointerPositions.value[id] ?: return
        val buttons = heldButtons[id]
        when {
            button !in buttons -> Unit
            buttons.isOnly(button) -> releasePointer(id)
            else -> {
                heldButtons.keepOnly(id, buttons - button)
                dispatchButtonReleases(id, position, buttons, buttons - button)
            }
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
        if (!isActiveAboveViewport) return unprocessed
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
                put(id, position - viewportOffset + rootOffset)
            }
        }.build()
        lastResolvedPointerPositions = ResolvedPointerPositions(unprocessed, rootOffset, viewportOffset, positions)
        return positions
    }

    private fun resolveHoveringPointerPosition(
        rawPointerOffset: Offset?,
        rootOffset: Offset,
        viewportOffset: Offset,
    ): Offset? = if (isActiveAboveViewport) rawPointerOffset?.let { it - viewportOffset + rootOffset } else rawPointerOffset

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
                pointerInputAwareActors.value.forEach { it.onPointerZoom(offset, factor) }
            }
        },
    ) }

    companion object {
        private const val CANCELLATION_GRACE_PERIOD_IN_TICKS = 2
    }
}
