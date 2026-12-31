/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

/**
 * The hand-written file of [PlayableProject]: Managers with functions the Blocks of [PlayableTypes] call, each counting its
 * calls, and the parent of some of its Actor types.
 */
object PlayableKotlin {
    const val PACKAGE = "${PlayableProject.PACKAGE_NAME}.words"

    /**
     * Where the file is, from the project's root.
     */
    const val PATH = "src/commonMain/kotlin/com/example/playable/words/Words.kt"

    /**
     * `Clockwork` has a function that takes time, as many frames as it is told, and `Horizon` an expensive one, which
     * Blocks check only every so often. A `Nestling` calls everything its types override as it is constructed, and a `Swimmer`
     * counts the frames it is told of the keys held on.
     */
    val text = """
        package $PACKAGE

        import androidx.compose.ui.geometry.Offset
        import androidx.compose.ui.input.key.Key
        import androidx.compose.ui.input.pointer.PointerId
        import com.pandulapeter.kubriko.actor.traits.Dynamic
        import com.pandulapeter.kubriko.actor.traits.Positionable
        import com.pandulapeter.kubriko.collision.Collidable
        import com.pandulapeter.kubriko.collision.CollisionDetector
        import com.pandulapeter.kubriko.collision.mask.CircleCollisionMask
        import com.pandulapeter.kubriko.creator.BlockSentence
        import com.pandulapeter.kubriko.creator.EventSentence
        import com.pandulapeter.kubriko.gamepadInput.GamepadButton
        import com.pandulapeter.kubriko.gamepadInput.GamepadInputAware
        import com.pandulapeter.kubriko.gamepadInput.GamepadInputManager
        import com.pandulapeter.kubriko.gamepadInput.GamepadState
        import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
        import com.pandulapeter.kubriko.keyboardInput.KeyboardInputAware
        import com.pandulapeter.kubriko.manager.Manager
        import com.pandulapeter.kubriko.pointerInput.PointerInputAware
        import kotlinx.collections.immutable.ImmutableSet
        import kotlinx.collections.immutable.PersistentMap
        import kotlinx.collections.immutable.persistentMapOf
        import kotlinx.collections.immutable.persistentSetOf

        abstract class Swimmer : KeyboardInputAware {
            private var frames = 0

            fun strokes() = frames

            override fun handleActiveKeys(activeKeys: ImmutableSet<Key>) {
                if (activeKeys.isNotEmpty()) frames++
            }
        }

        class Clockwork : Manager() {
            private var turnsLeft = 0f
            var windings = 0
                private set
            var steps = 0
                private set

            @BlockSentence("Wind the clockwork {turns} times", step = "unwind")
            fun wind(turns: Float) {
                turnsLeft = turns
                windings++
            }

            fun unwind(deltaTimeInMilliseconds: Int): Boolean {
                steps++
                turnsLeft -= 1f
                return turnsLeft > 0f && deltaTimeInMilliseconds >= 0
            }
        }

        class Horizon : Manager() {
            var hasShip = false
            var looks = 0
                private set

            @BlockSentence("there is a ship on the horizon", isExpensive = true)
            fun showsShip(): Boolean {
                looks++
                return hasShip
            }
        }

        private val gamepad = GamepadInputManager.newInstance().gamepads.first()

        abstract class Nestling : Positionable, Dynamic, Collidable, KeyboardInputAware, PointerInputAware, GamepadInputAware {
            abstract var volume: Float
            override val collisionMask = CircleCollisionMask(initialRadius = 20f.sceneUnit)

            init {
                volume = 2f
                chirp()
                update(16)
                onKeyPressed(Key.Spacebar)
                handleActiveKeys(persistentSetOf(Key.Spacebar))
                onKeyReleased(Key.Spacebar)
                handleActivePointers(persistentMapOf())
                onPointerPressed(PointerId(0L), Offset.Zero)
                onPointerReleased(PointerId(0L), Offset.Zero)
                onPointerOffsetChanged(null, Offset.Zero)
                onPointerDrag(Offset.Zero)
                onPointerZoom(Offset.Zero, 2f)
                onPointerEnteringTheViewport()
                onPointerLeavingTheViewport()
                handleGamepadState(gamepad)
                onGamepadButtonPressed(gamepad, GamepadButton.SOUTH)
                onGamepadButtonReleased(gamepad, GamepadButton.SOUTH)
                onGamepadConnected(gamepad)
                onGamepadDisconnected(gamepad)
                (this as CollisionDetector).onCollisionDetected(listOf(this))
                onRemoved()
            }

            fun chirp() = onChirped(1f)

            @EventSentence("When it chirps {times} times")
            protected open fun onChirped(times: Float) = Unit

            override fun update(deltaTimeInMilliseconds: Int) = Unit

            override fun onKeyPressed(key: Key) = Unit

            override fun handleActiveKeys(activeKeys: ImmutableSet<Key>) = Unit

            override fun onKeyReleased(key: Key) = Unit

            override fun handleActivePointers(pointers: PersistentMap<PointerId, Offset>) = Unit

            override fun onPointerPressed(pointerId: PointerId, screenOffset: Offset) = Unit

            override fun onPointerReleased(pointerId: PointerId, screenOffset: Offset) = Unit

            override fun onPointerOffsetChanged(pointerId: PointerId?, screenOffset: Offset) = Unit

            override fun onPointerDrag(screenOffset: Offset) = Unit

            override fun onPointerZoom(position: Offset, factor: Float) = Unit

            override fun onPointerEnteringTheViewport() = Unit

            override fun onPointerLeavingTheViewport() = Unit

            override fun handleGamepadState(gamepad: GamepadState) = Unit

            override fun onGamepadButtonPressed(gamepad: GamepadState, button: GamepadButton) = Unit

            override fun onGamepadButtonReleased(gamepad: GamepadState, button: GamepadButton) = Unit

            override fun onGamepadConnected(gamepad: GamepadState) = Unit

            override fun onGamepadDisconnected(gamepad: GamepadState) = Unit
        }
    """.trimIndent() + "\n"
}
