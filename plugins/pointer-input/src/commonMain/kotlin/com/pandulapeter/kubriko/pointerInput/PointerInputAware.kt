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
import com.pandulapeter.kubriko.actor.Actor
import kotlinx.collections.immutable.PersistentMap

/**
 * An interface for actors that can react to pointer input (touch, mouse, etc.).
 *
 * Actors implementing this interface are automatically notified of pointer events
 * by the [PointerInputManager], also while the game is paused, but not while it is unfocused.
 *
 * Positions are in screen pixels from the viewport's top-left corner; `Offset.toSceneOffset(viewportManager)` converts one to the scene.
 */
interface PointerInputAware : Actor {

    /**
     * Called on every tick while at least one pointer is pressed, with the positions of all pressed pointers. It isn't
     * called with an empty map once the last one is released.
     *
     * @param pointers A map of [PointerId]s to their current positions in screen pixels.
     */
    fun handleActivePointers(pointers: PersistentMap<PointerId, Offset>) = Unit

    /**
     * Called when a button of a pointer is pressed: a touch or a stylus touching the screen, which is always
     * [PointerButton.Primary], or one of the mouse's buttons, including one pressed while others are held.
     *
     * The pointer is pressed (in [PointerInputManager.pressedPointerPositions]) from its first button to its last. To react
     * to that alone, whichever button it is, check `pressedButtons.isOnly(button)`.
     *
     * Overriding this replaces the deprecated two-argument [onPointerPressed], which the default implementation calls
     * for a pointer's first button.
     *
     * @param pointerId The unique ID of the pointer.
     * @param screenOffset The position of the pointer in screen pixels.
     * @param button The button that was pressed.
     * @param pressedButtons Every button the pointer holds now, [button] included.
     */
    fun onPointerPressed(
        pointerId: PointerId,
        screenOffset: Offset,
        button: PointerButton,
        pressedButtons: PointerButtonSet,
    ) {
        if (pressedButtons.isOnly(button)) {
            @Suppress("DEPRECATION")
            onPointerPressed(pointerId, screenOffset)
        }
    }

    /**
     * Called when a pointer's first button is pressed.
     *
     * @param pointerId The unique ID of the pointer.
     * @param screenOffset The position of the pointer in screen pixels.
     */
    @Deprecated(
        message = "Override the variant that also receives the button: this one is only called for a pointer's first button.",
        replaceWith = ReplaceWith("onPointerPressed(pointerId, screenOffset, button, pressedButtons)"),
    )
    fun onPointerPressed(pointerId: PointerId, screenOffset: Offset) = Unit

    /**
     * Called when a button of a pointer is released: a touch or a stylus leaving the screen, or one of the mouse's
     * buttons, including one released while others are still held.
     *
     * The pointer stops being pressed when its last button is released. To react to that alone, whichever button it is,
     * check `pressedButtons.isEmpty`.
     *
     * Also dispatched for every held button when the window loses focus (the platform may steal an in-flight touch
     * without sending a release), so actors that track pointer state should treat this as the authoritative signal to
     * clear it. In that case [screenOffset] is the pointer's last known position.
     *
     * Overriding this replaces the deprecated two-argument [onPointerReleased], which the default implementation calls
     * for a pointer's last button.
     *
     * @param pointerId The unique ID of the pointer.
     * @param screenOffset The position of the pointer in screen pixels.
     * @param button The button that was released.
     * @param pressedButtons The buttons the pointer still holds, empty once it is no longer pressed.
     */
    fun onPointerReleased(
        pointerId: PointerId,
        screenOffset: Offset,
        button: PointerButton,
        pressedButtons: PointerButtonSet,
    ) {
        if (pressedButtons.isEmpty) {
            @Suppress("DEPRECATION")
            onPointerReleased(pointerId, screenOffset)
        }
    }

    /**
     * Called when a pointer's last button is released, also when the window loses focus while it is held.
     *
     * @param pointerId The unique ID of the pointer.
     * @param screenOffset The position of the pointer in screen pixels.
     */
    @Deprecated(
        message = "Override the variant that also receives the button: this one is only called for a pointer's last button.",
        replaceWith = ReplaceWith("onPointerReleased(pointerId, screenOffset, button, pressedButtons)"),
    )
    fun onPointerReleased(pointerId: PointerId, screenOffset: Offset) = Unit

    /**
     * Called when the position of a pointer (either pressed or hovering) changes. A hovering pointer is only reported when
     * its position actually differs from the last one reported, although a platform may repeat it (Compose does after
     * every layout pass); a pressed one is reported with every event that names it.
     *
     * @param pointerId The unique ID of the pointer, or null if it's a hovering pointer without an ID.
     * @param screenOffset The new position of the pointer in screen pixels.
     */
    fun onPointerOffsetChanged(pointerId: PointerId?, screenOffset: Offset) = Unit

    /**
     * Called when a pointer is dragged across the screen.
     *
     * @param screenOffset The movement since the last event in screen pixels, not the position of the pointer.
     */
    fun onPointerDrag(screenOffset: Offset) = Unit

    /**
     * Called when a pinch-to-zoom or scroll-to-zoom gesture is detected.
     *
     * @param position The center of the zoom gesture in screen pixels.
     * @param factor The zoom factor. Values > 1 mean zoom in, values < 1 mean zoom out.
     */
    fun onPointerZoom(position: Offset, factor: Float) = Unit

    /**
     * Called when a pointer enters the viewport bounds.
     */
    fun onPointerEnteringTheViewport() = Unit

    /**
     * Called when a pointer leaves the viewport bounds.
     */
    fun onPointerLeavingTheViewport() = Unit
}
