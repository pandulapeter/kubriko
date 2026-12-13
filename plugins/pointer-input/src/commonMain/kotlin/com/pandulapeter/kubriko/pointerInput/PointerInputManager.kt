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

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerId
import com.pandulapeter.kubriko.manager.Manager
import kotlinx.collections.immutable.PersistentMap
import kotlinx.coroutines.flow.StateFlow

/**
 * Manager responsible for handling pointer input (touch, mouse, etc.).
 *
 * It tracks the positions of all pressed and hovering pointers, and the buttons pressed pointers hold.
 *
 * On Desktop only the mouse is handled, since Compose does not support touchscreens there: under the JetBrains
 * Runtime a tap on a Windows or Linux touchscreen arrives as a mouse click once the finger lifts, and a drag as mouse
 * wheel scrolling, which is reported through [PointerInputAware.onPointerZoom]. The plugin's README describes this in
 * detail.
 */
sealed class PointerInputManager(
    isLoggingEnabled: Boolean,
    instanceNameForLogging: String?,
) : Manager(
    isLoggingEnabled = isLoggingEnabled,
    instanceNameForLogging = instanceNameForLogging,
    classNameForLogging = "PointerInputManager",
) {
    /**
     * Map of currently pressed pointer IDs to their positions in screen pixels.
     */
    abstract val pressedPointerPositions: StateFlow<PersistentMap<PointerId, Offset>>

    /**
     * The position of the hovering pointer in screen pixels, if any.
     */
    abstract val hoveringPointerPosition: StateFlow<Offset?>

    /**
     * Attempts to move the hovering pointer to the specified [offset].
     *
     * Note: This only works on Desktop and might require special permissions (accessibility on MacOS for example).
     * On desktop it needs the engine's `windowState` to be set.
     *
     * @return True if the pointer was moved, false otherwise.
     */
    abstract fun tryToMoveHoveringPointer(offset: Offset): Boolean

    /**
     * The buttons the pointer [id] holds: every button pressed since its first and not yet released, and for the one tick
     * a pointer tapped between two ticks is reported to [PointerInputAware.handleActivePointers], the buttons it was
     * tapped with. Empty for a pointer that isn't pressed. A touch or a stylus holds [PointerButton.Primary] alone.
     * Reading it never allocates.
     *
     * @param id The pointer to check, as [pressedPointerPositions] and the callbacks of [PointerInputAware] name it.
     */
    abstract fun getPressedButtons(id: PointerId): PointerButtonSet

    /**
     * Presses the pointer [id] at [position] with [PointerButton.Primary], as a touch or the left mouse button would. The
     * same as calling the variant that takes a button with that one.
     *
     * @param id The pointer to press, to be named again by [movePointer] and [releasePointer].
     * @param position Where it is pressed, in pixels within the viewport, as the device's events report it.
     */
    fun pressPointer(id: PointerId, position: Offset) = pressPointer(id, position, PointerButton.Primary)

    /**
     * Presses [button] of the pointer [id] at [position] as if it came from a touch or a mouse button:
     * [PointerInputAware.onPointerPressed] is called right away, and the pointer is in [pressedPointerPositions] and
     * [PointerInputAware.handleActivePointers] until [releasePointer] releases it. For input that has no pointer device
     * behind it, such as a test, a replay, or a guided tutorial. Pressing a further button of a pressed pointer adds it to
     * the buttons the pointer holds, where it stays (the pointer's position doesn't change); pressing a button it already
     * holds does nothing, and nothing is pressed while the instance isn't focused, the same as for the device's own
     * events, which can also move or release it. Any [id] can be used, on every platform. Call it on the main thread,
     * where the device's own events arrive, or, for an instance nothing shows, on the thread that ticks it.
     *
     * @param id The pointer to press, to be named again by [movePointer] and [releasePointer].
     * @param position Where it is pressed, in pixels within the viewport, as the device's events report it. Ignored when
     * the pointer is already pressed.
     * @param button The button to press.
     */
    abstract fun pressPointer(id: PointerId, position: Offset, button: PointerButton)

    /**
     * Moves the pointer [id] to [position], calling [PointerInputAware.onPointerOffsetChanged] right away. A pressed pointer is
     * dragged, its position in [pressedPointerPositions] following on the next tick; one that isn't pressed hovers, becoming
     * the [hoveringPointerPosition], as a mouse moved without a button does, and reports nothing when moved to where it already
     * hovers. Nothing moves while the instance isn't focused.
     * Drags and zooms ([PointerInputAware.onPointerDrag], [PointerInputAware.onPointerZoom]) are only recognized in the
     * device's own events. Call it on the main thread, where the device's own events arrive, or, for an instance nothing shows, on the thread that ticks it.
     *
     * @param id The pointer to move.
     * @param position Where it moves, in pixels within the viewport.
     */
    abstract fun movePointer(id: PointerId, position: Offset)

    /**
     * Releases every button of the pointer [id] where it was last moved to, calling [PointerInputAware.onPointerReleased]
     * right away, once per button, the last time with no button left. Releasing a pointer that isn't pressed does
     * nothing. Call it on the main thread, where the device's own events arrive, or, for an instance nothing shows, on the
     * thread that ticks it.
     *
     * @param id The pointer to release, pressed by [pressPointer] or by the device.
     */
    abstract fun releasePointer(id: PointerId)

    /**
     * Releases [button] of the pointer [id] where it was last moved to, calling [PointerInputAware.onPointerReleased]
     * right away. The pointer stays pressed while it holds other buttons, and is released with its last one. Releasing a
     * button the pointer doesn't hold does nothing. Call it on the main thread, where the device's own events arrive, or,
     * for an instance nothing shows, on the thread that ticks it.
     *
     * @param id The pointer whose button to release, pressed by [pressPointer] or by the device.
     * @param button The button to release.
     */
    abstract fun releasePointer(id: PointerId, button: PointerButton)

    companion object {
        /**
         * Creates a new [PointerInputManager] instance.
         *
         * @param isActiveAboveViewport Whether the manager should receive input even when the pointer is outside the viewport.
         * @param isLoggingEnabled Whether to enable logging for this manager.
         * @param instanceNameForLogging Optional name for logging purposes.
         */
        fun newInstance(
            isActiveAboveViewport: Boolean = false,
            isLoggingEnabled: Boolean = false,
            instanceNameForLogging: String? = null,
        ): PointerInputManager = PointerInputManagerImpl(
            isActiveAboveViewport = isActiveAboveViewport,
            isLoggingEnabled = isLoggingEnabled,
            instanceNameForLogging = instanceNameForLogging,
        )
    }
}
