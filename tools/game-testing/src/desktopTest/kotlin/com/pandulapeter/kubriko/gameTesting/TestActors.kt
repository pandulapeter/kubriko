/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.gameTesting

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.pointer.PointerId
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.actor.traits.Disposable
import com.pandulapeter.kubriko.actor.traits.Dynamic
import com.pandulapeter.kubriko.gamepadInput.GamepadButton
import com.pandulapeter.kubriko.gamepadInput.GamepadInputAware
import com.pandulapeter.kubriko.gamepadInput.GamepadState
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.keyboardInput.KeyboardInputAware
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.pointerInput.PointerButton
import com.pandulapeter.kubriko.pointerInput.PointerButtonSet
import com.pandulapeter.kubriko.pointerInput.PointerInputAware
import com.pandulapeter.kubriko.serialization.Serializable
import com.pandulapeter.kubriko.serialization.SerializableMetadata
import kotlinx.collections.immutable.ImmutableSet

/**
 * Counts its frames and the time they took.
 */
internal class FrameCounter : Dynamic {
    var frames = 0
    val deltas = mutableListOf<Int>()

    override fun update(deltaTimeInMilliseconds: Int) {
        frames++
        deltas.add(deltaTimeInMilliseconds)
    }
}

/**
 * Walks one unit a millisecond to the right while the right arrow is held.
 */
internal class Walker : Dynamic, KeyboardInputAware {
    var x = 0f
    private var isWalking = false

    override fun handleActiveKeys(activeKeys: ImmutableSet<Key>) {
        isWalking = Key.DirectionRight in activeKeys
    }

    override fun update(deltaTimeInMilliseconds: Int) {
        if (isWalking) x += deltaTimeInMilliseconds
    }
}

/**
 * Adds a [Coin] on its first frame.
 */
internal class Spawner : Dynamic {
    private lateinit var actorManager: ActorManager
    private var hasSpawned = false

    override fun onAdded(kubriko: Kubriko) {
        actorManager = kubriko.get()
    }

    override fun update(deltaTimeInMilliseconds: Int) {
        if (!hasSpawned) {
            hasSpawned = true
            actorManager.add(Coin())
        }
    }
}

internal class Coin : Actor

/**
 * Adds a [Coin] as it is added, and another as it is removed, from the Actor queue's own thread.
 */
internal class CoinDropper : Actor {
    private lateinit var actorManager: ActorManager

    override fun onAdded(kubriko: Kubriko) {
        actorManager = kubriko.get()
        actorManager.add(Coin())
    }

    override fun onRemoved() = actorManager.add(Coin())
}

/**
 * Remembers whether the game disposed it.
 */
internal class Resource : Disposable {
    var isDisposed = false

    override fun dispose() {
        isDisposed = true
    }
}

/**
 * Writes down the pointer and gamepad events it receives.
 */
internal class InputRecorder : PointerInputAware, GamepadInputAware {
    val events = mutableListOf<String>()

    override fun onPointerPressed(pointerId: PointerId, screenOffset: Offset, button: PointerButton, pressedButtons: PointerButtonSet) {
        events.add("pressed ${pointerId.value}${button.describe()} at ${screenOffset.x}, ${screenOffset.y}")
    }

    override fun onPointerOffsetChanged(pointerId: PointerId?, screenOffset: Offset) {
        events.add("moved ${pointerId?.value} to ${screenOffset.x}, ${screenOffset.y}")
    }

    override fun onPointerReleased(pointerId: PointerId, screenOffset: Offset, button: PointerButton, pressedButtons: PointerButtonSet) {
        events.add("released ${pointerId.value}${button.describe()} at ${screenOffset.x}, ${screenOffset.y}")
    }

    private fun PointerButton.describe() = if (this == PointerButton.Primary) "" else " $this"

    override fun onGamepadButtonPressed(gamepad: GamepadState, button: GamepadButton) {
        events.add("pressed $button on ${gamepad.index}")
    }

    override fun onGamepadButtonReleased(gamepad: GamepadState, button: GamepadButton) {
        events.add("released $button on ${gamepad.index}")
    }
}

/**
 * An Actor of a Scene, with a height.
 */
internal class Tree(val height: Int) : Serializable<Tree> {
    override fun save() = State(height)

    class State(private val height: Int) : Serializable.State<Tree> {
        override fun restore() = Tree(height)

        override fun serialize() = height.toString()
    }

    companion object {
        val metadata = SerializableMetadata<Tree>(typeId = "tree", deserializeState = { State(it.toInt()) })
    }
}
