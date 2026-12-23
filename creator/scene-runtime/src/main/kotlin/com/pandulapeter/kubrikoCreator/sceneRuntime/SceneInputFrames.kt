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
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.pointer.PointerId
import com.pandulapeter.kubriko.keyboardInput.KeyboardInputAware
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.actorsOfType
import com.pandulapeter.kubriko.pointerInput.PointerButton
import com.pandulapeter.kubriko.pointerInput.PointerButtonSet
import com.pandulapeter.kubriko.pointerInput.PointerInputAware

/**
 * Has a Scene drawn again ([request]) after input its Actors hear about, which Kubriko tells them between two ticks: an
 * Actor type of the project that follows the pointer or a key changes itself then. It is an Actor so that it hears
 * exactly what they do, and asks for nothing while it is the only one listening, since moving the pointer over a Scene
 * would otherwise draw all of it on every frame.
 */
internal class SceneInputFrames(
    actorManager: ActorManager,
    private val request: () -> Unit,
) : PointerInputAware, KeyboardInputAware {
    private val pointerListeners = actorManager.actorsOfType<PointerInputAware>()
    private val keyListeners = actorManager.actorsOfType<KeyboardInputAware>()

    override fun onPointerPressed(pointerId: PointerId, screenOffset: Offset, button: PointerButton, pressedButtons: PointerButtonSet) = onPointerInput()

    override fun onPointerReleased(pointerId: PointerId, screenOffset: Offset, button: PointerButton, pressedButtons: PointerButtonSet) = onPointerInput()

    override fun onPointerOffsetChanged(pointerId: PointerId?, screenOffset: Offset) = onPointerInput()

    override fun onPointerDrag(screenOffset: Offset) = onPointerInput()

    override fun onPointerZoom(position: Offset, factor: Float) = onPointerInput()

    override fun onPointerEnteringTheViewport() = onPointerInput()

    override fun onPointerLeavingTheViewport() = onPointerInput()

    override fun onKeyPressed(key: Key) = onKeyInput()

    override fun onKeyReleased(key: Key) = onKeyInput()

    private fun onPointerInput() {
        if (pointerListeners.value.size > 1) request()
    }

    private fun onKeyInput() {
        if (keyListeners.value.size > 1) request()
    }
}
