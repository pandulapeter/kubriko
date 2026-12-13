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
import com.pandulapeter.kubriko.gamepadInput.GamepadButton
import com.pandulapeter.kubriko.gamepadInput.GamepadInputManager
import com.pandulapeter.kubriko.gamepadInput.VirtualGamepad
import com.pandulapeter.kubriko.helpers.ManualTickSource
import com.pandulapeter.kubriko.helpers.TickSource
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.keyboardInput.KeyboardInputManager
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.Manager
import com.pandulapeter.kubriko.manager.ViewportManager
import com.pandulapeter.kubriko.pointerInput.PointerButton
import com.pandulapeter.kubriko.pointerInput.PointerInputManager
import com.pandulapeter.kubriko.serialization.SerializationManager
import com.pandulapeter.kubriko.types.SceneOffset

/**
 * A game played without a window, in a test: the [Kubriko] instance made from the Managers passed to [gameTest], whose
 * time moves only when the test advances it, and whose input comes from the test rather than from a keyboard, a pointer,
 * or a gamepad. Nothing is drawn and no audio plays (both need the viewport), while everything else runs as in the game:
 * the Managers, the Actors, and the sprites loading.
 *
 * Every call waits for what it started to be applied before it returns: the Actors added or removed by the test, or by
 * the game during the frames it advanced, are in the scene, and the Managers' lists of them are up to date. So a test
 * reads what it just did, and the same test plays the same way every time.
 *
 * Use it only from the block passed to [gameTest], on the thread that runs it.
 */
class GameTest internal constructor(
    /**
     * The game's instance, for anything the test needs beyond what this class offers.
     */
    val kubriko: Kubriko,
    private val tickSource: ManualTickSource,
    /**
     * How long a frame is when time advances, in milliseconds.
     */
    val frameDurationInMilliseconds: Int,
) {
    private val actorQueue = ActorQueue(kubriko.get<ActorManager>())

    /**
     * How much game time has passed since the game started, in milliseconds.
     */
    var gameTimeInMilliseconds: Long = 0
        private set

    /**
     * Advances the game by [count] frames, each [frameDurationInMilliseconds] long.
     */
    fun advanceFrames(count: Int = 1) {
        require(count >= 0) { "The number of frames can't be negative: $count." }
        repeat(count) { advance(frameDurationInMilliseconds) }
    }

    /**
     * Advances the game by [milliseconds] of game time, in frames [frameDurationInMilliseconds] long, the last one
     * shorter if [milliseconds] isn't a whole number of frames.
     */
    fun advanceBy(milliseconds: Long) {
        require(milliseconds >= 0) { "The time to advance by can't be negative: $milliseconds ms." }
        var remainingTime = milliseconds
        while (remainingTime > 0) {
            val frameTime = minOf(remainingTime, frameDurationInMilliseconds.toLong()).toInt()
            advance(frameTime)
            remainingTime -= frameTime
        }
    }

    /**
     * Advances the game frame by frame until [condition] holds, checking it before the first frame too, and fails the
     * test if it doesn't hold within [timeoutInMilliseconds] of game time.
     *
     * @return How much game time passed, in milliseconds.
     */
    fun advanceUntil(
        timeoutInMilliseconds: Long = DEFAULT_CONDITION_TIMEOUT_IN_MILLISECONDS,
        condition: () -> Boolean,
    ): Long {
        val startTime = gameTimeInMilliseconds
        while (!condition()) {
            val elapsedTime = gameTimeInMilliseconds - startTime
            if (elapsedTime >= timeoutInMilliseconds) {
                throw AssertionError("The condition didn't hold within $timeoutInMilliseconds ms of game time.")
            }
            advance(minOf(frameDurationInMilliseconds.toLong(), timeoutInMilliseconds - elapsedTime).toInt())
        }
        return gameTimeInMilliseconds - startTime
    }

    /**
     * The Manager of type [T] among the ones the game was made with.
     */
    inline fun <reified T : Manager> manager(): T = kubriko.get<T>()

    /**
     * Every Actor of type [T] in the scene, in the order they were added.
     */
    inline fun <reified T> actors(): List<T> = allActors().filterIsInstance<T>()

    /**
     * The one Actor of type [T] in the scene. Fails the test if there is none, or more than one.
     */
    inline fun <reified T> actor(): T {
        val actors = actors<T>()
        if (actors.size != 1) {
            throw AssertionError("Expected exactly one ${T::class.simpleName} in the scene, found ${actors.size}.")
        }
        return actors.single()
    }

    /**
     * Every Actor in the scene.
     */
    fun allActors(): List<Actor> = actorManager.allActors.value

    /**
     * Adds [actors] to the scene, returning once they are in it.
     */
    fun add(vararg actors: Actor) {
        actorManager.add(*actors)
        actorQueue.awaitProcessed()
    }

    /**
     * Removes [actors] from the scene, returning once they are gone.
     */
    fun remove(vararg actors: Actor) {
        actorManager.remove(*actors)
        actorQueue.awaitProcessed()
    }

    /**
     * Replaces every Actor in the scene with the ones [sceneJson] describes, read by the game's [SerializationManager],
     * returning once they are in the scene. Actors kept across Scenes in the game (such as Managers that are Actors too)
     * are added again by the test.
     *
     * @param sceneJson A Scene, as `SerializationManager.serializeActors` writes it.
     */
    fun loadScene(sceneJson: String) {
        val actors = kubriko.get(SerializationManager::class).deserializeActors(sceneJson)
        actorManager.removeAll()
        actorManager.add(actors)
        actorQueue.awaitProcessed()
    }

    /**
     * Presses [key], as the keyboard would, until [release] releases it. Needs a [KeyboardInputManager].
     */
    fun press(key: Key) = keyboardInputManager.pressKey(key)

    /**
     * Releases [key].
     */
    fun release(key: Key) = keyboardInputManager.releaseKey(key)

    /**
     * Holds [key] down for [milliseconds] of game time, then releases it.
     */
    fun hold(key: Key, milliseconds: Long) {
        press(key)
        advanceBy(milliseconds)
        release(key)
    }

    /**
     * Presses a pointer at [position] in the scene, as a touch or the primary mouse button would, until [releasePointer]
     * releases it. Needs a [PointerInputManager].
     *
     * @param pointerId Which pointer, so that several can be held at once.
     */
    fun pressPointer(position: SceneOffset, pointerId: PointerId = DEFAULT_POINTER_ID) =
        pressPointer(position, PointerButton.Primary, pointerId)

    /**
     * Presses [button] of a pointer at [position] in the scene, as a mouse button would, until [releasePointer] releases
     * it. A further button pressed while the pointer is held joins the ones it holds, where the pointer is. Needs a
     * [PointerInputManager].
     *
     * @param button Which button, such as [PointerButton.Secondary] for a right-click.
     * @param pointerId Which pointer, so that several can be held at once.
     */
    fun pressPointer(position: SceneOffset, button: PointerButton, pointerId: PointerId = DEFAULT_POINTER_ID) =
        pointerInputManager.pressPointer(pointerId, position.toViewportPixels(), button)

    /**
     * Moves a pointer to [position] in the scene: a pressed one is dragged there, one that isn't hovers there.
     */
    fun movePointer(position: SceneOffset, pointerId: PointerId = DEFAULT_POINTER_ID) =
        pointerInputManager.movePointer(pointerId, position.toViewportPixels())

    /**
     * Releases a pointer, with every button it holds, where it was last pressed or moved to.
     */
    fun releasePointer(pointerId: PointerId = DEFAULT_POINTER_ID) = pointerInputManager.releasePointer(pointerId)

    /**
     * Releases [button] of a pointer where it was last pressed or moved to. The pointer stays pressed while it holds
     * other buttons.
     */
    fun releasePointer(button: PointerButton, pointerId: PointerId = DEFAULT_POINTER_ID) =
        pointerInputManager.releasePointer(pointerId, button)

    /**
     * The gamepad the test plays with in the [gamepadIndex] slot, connected on first use: its sticks, triggers, and
     * buttons reach the game on the next frame, as a controller's do. Needs a [GamepadInputManager].
     */
    fun gamepad(gamepadIndex: Int = 0): VirtualGamepad = gamepadInputManager.connectVirtualGamepad(gamepadIndex)

    /**
     * Presses [button] of the gamepad in the [gamepadIndex] slot, reaching the game on the next frame.
     */
    fun press(button: GamepadButton, gamepadIndex: Int = 0) = gamepad(gamepadIndex).press(button)

    /**
     * Releases [button] of the gamepad in the [gamepadIndex] slot, reaching the game on the next frame.
     */
    fun release(button: GamepadButton, gamepadIndex: Int = 0) = gamepad(gamepadIndex).release(button)

    /**
     * Returns the number of bytes a frame of the game allocated beyond what a frame of the engine alone does, measured
     * over [measuredFrames] frames after [warmUpFrames] that give the JIT time to compile the game's code, as
     * [measureAllocatedBytesPerRun] measures it (so the JVM's own one-off allocations don't count), so a test can hold
     * the game's hot paths to allocating nothing. The engine's own share (the runtime counters its
     * `MetadataManager` publishes, which box a `Long` every frame) is measured on an instance with nothing but the
     * default Managers right before, and taken off. Only the frame itself is measured: Actors the game adds or removes
     * are applied on another thread, so measure a game that is settled. Fails the test if the JVM can't measure
     * allocation.
     */
    fun measureAllocatedBytesPerFrame(warmUpFrames: Int = 2_000, measuredFrames: Int = 2_000): Double {
        val engineBytes = measureEngineAllocatedBytesPerFrame(warmUpFrames, measuredFrames)
        val gameBytes = measureAllocatedBytesPerRun(warmUpRuns = warmUpFrames, measuredRuns = measuredFrames) {
            tickSource.tick(frameDurationInMilliseconds)
        }
        gameTimeInMilliseconds += (warmUpFrames + measuredFrames).toLong() * frameDurationInMilliseconds
        actorQueue.awaitProcessed()
        return (gameBytes - engineBytes).coerceAtLeast(0.0)
    }

    private fun measureEngineAllocatedBytesPerFrame(warmUpFrames: Int, measuredFrames: Int): Double {
        val engineTickSource = TickSource.manual()
        val engine = Kubriko.newInstance(tickSource = engineTickSource)
        return try {
            engine.get<ViewportManager>().setHeadlessSize(kubriko.get<ViewportManager>().size.value)
            engineTickSource.start()
            measureAllocatedBytesPerRun(warmUpRuns = warmUpFrames, measuredRuns = measuredFrames) {
                engineTickSource.tick(frameDurationInMilliseconds)
            }
        } finally {
            engine.dispose()
        }
    }

    private val actorManager get() = kubriko.get<ActorManager>()

    private val keyboardInputManager get() = kubriko.get<KeyboardInputManager>()

    private val pointerInputManager get() = kubriko.get<PointerInputManager>()

    private val gamepadInputManager get() = kubriko.get<GamepadInputManager>()

    private fun advance(deltaTimeInMilliseconds: Int) {
        tickSource.tick(deltaTimeInMilliseconds)
        gameTimeInMilliseconds += deltaTimeInMilliseconds
        actorQueue.awaitProcessed()
    }

    private fun SceneOffset.toViewportPixels(): Offset {
        val viewportManager = kubriko.get<ViewportManager>()
        val camera = viewportManager.cameraPosition.value
        val scale = viewportManager.scaleFactor.value
        val size = viewportManager.size.value
        return Offset(
            x = (x.raw - camera.x.raw) * scale.horizontal + size.width / 2f,
            y = (y.raw - camera.y.raw) * scale.vertical + size.height / 2f,
        )
    }

    private companion object {
        const val DEFAULT_CONDITION_TIMEOUT_IN_MILLISECONDS = 10_000L
        val DEFAULT_POINTER_ID = PointerId(0L)
    }
}
