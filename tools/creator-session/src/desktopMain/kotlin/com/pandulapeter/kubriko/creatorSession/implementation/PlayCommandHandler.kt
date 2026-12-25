/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.creatorSession.implementation

import androidx.compose.ui.Alignment
import androidx.compose.ui.unit.IntSize
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.actor.traits.Positionable
import com.pandulapeter.kubriko.creatorSession.protocol.ImageRegion
import com.pandulapeter.kubriko.creatorSession.protocol.SessionCommand
import com.pandulapeter.kubriko.creatorSession.protocol.SessionMessage
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.ViewportManager
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import org.jetbrains.skiko.SkiaLayer
import java.awt.AWTEvent
import java.awt.Component
import java.awt.Container
import java.awt.Desktop
import java.awt.EventQueue
import java.awt.Toolkit
import java.awt.Window
import java.awt.event.KeyEvent
import java.util.Base64
import java.util.concurrent.Executors

/**
 * Carries out the [SessionCommand]s Kubriko Creator sends while the game runs, answering each through [send]: one at a
 * time and in order, but for those that only look at the game, which are a sequence of their own.
 *
 * Key presses go straight to the AWT event listeners, which is where Kubriko's keyboard input reads them, so they
 * reach the game whichever window has the keyboard focus. Screenshots come from the game's own rendering, so they
 * need no screen recording permission.
 */
internal class PlayCommandHandler(
    private val send: (SessionMessage) -> Unit,
    private val findWindow: () -> Window? = ::findGameWindow,
    private val sleep: (Long) -> Unit = Thread::sleep,
    private val hasActorsInView: () -> Boolean? = ::hasGameActorsInView,
    private val locateActors: (actorTypes: Set<String>, imageSize: IntSize) -> ImageRegion? = ::locateGameActors,
    private val game: RunningGame = RunningGame.ofThisProcess,
) {
    private val worker = newWorker("kubriko-creator-commands")

    /**
     * Carries out what only looks at the game, so that it doesn't wait until the keys of a long press are released.
     */
    private val observer = newWorker("kubriko-creator-observer")
    private val actorReader = ActorReader(game)
    private val stateDisplay = StateDisplay(game)

    private fun newWorker(name: String) = Executors.newSingleThreadExecutor { runnable -> Thread(runnable, name).apply { isDaemon = true } }

    fun handle(command: SessionCommand) {
        val executor = if (command is SessionCommand.ReadActors || command is SessionCommand.ReadGame || command is SessionCommand.ShowStates) observer else worker
        executor.execute { send(carryOut(command)) }
    }

    internal fun carryOut(command: SessionCommand): SessionMessage = try {
        when (command) {
            is SessionCommand.BringToFront -> {
                val window = requireWindow()
                onEventThread { bringToFront(window) }
                awaitFocus { window.isFocused }
                SessionMessage.CommandDone(command.id)
            }
            is SessionCommand.PressKeys -> {
                val keyCodes = command.keys.map { name -> keyCodeOf(name) ?: throw CommandException("There's no key called $name.") }
                val window = requireWindow()
                if (!awaitFocus { window.isFocused }) throw CommandException(
                    "The game's window didn't get the keyboard focus, so no keys were pressed. Another app may have taken it; try again.",
                )
                pressKeys(window, keyCodes, command.durationInMilliseconds)
                SessionMessage.CommandDone(command.id)
            }
            is SessionCommand.CaptureScreen -> {
                val window = requireWindow()
                SessionMessage.Screenshot(
                    id = command.id,
                    png = Base64.getEncoder().encodeToString(onEventThread { capture(window, command.maximumWidth) }),
                )
            }
            is SessionCommand.AwaitActorsDrawn -> {
                val isDrawing = hasActorsInView() ?: throw noInstances()
                if (!isDrawing && poll(command.timeoutInMilliseconds) { true.takeIf { hasActorsInView() == true } } == null) throw CommandException(
                    "The game drew no Actors within ${command.timeoutInMilliseconds} ms.",
                )
                // Actors are culled into view on a tick, and drawn on a frame after it.
                sleep(DRAW_SETTLE_TIME_IN_MILLISECONDS)
                SessionMessage.CommandDone(command.id)
            }
            is SessionCommand.PressKeySteps -> {
                val holds = command.steps.map { step -> step.keys.map { name -> keyCodeOf(name) ?: throw CommandException("There's no key called $name.") } to step.durationInMilliseconds }
                val window = requireWindow()
                if (!awaitFocus { window.isFocused }) throw CommandException(
                    "The game's window didn't get the keyboard focus, so no keys were pressed. Another app may have taken it; try again.",
                )
                holds.forEach { (keyCodes, duration) -> pressKeys(window, keyCodes, duration) }
                command.screenshotWidth?.let { width ->
                    SessionMessage.Screenshot(command.id, Base64.getEncoder().encodeToString(onEventThread { capture(window, width) }))
                } ?: SessionMessage.CommandDone(command.id)
            }
            is SessionCommand.CaptureActors -> {
                if (game.instances == null) throw noInstances()
                val window = requireWindow()
                // On the thread the game ticks on, so the Actors are where the image shows them, and reading their bounds races nothing.
                val (png, region) = onEventThread {
                    grab(window).use { image ->
                        encode(image, command.maximumWidth) to locateActors(command.actorTypes.toSet(), IntSize(image.width, image.height))
                    }
                }
                SessionMessage.ActorsCaptured(command.id, Base64.getEncoder().encodeToString(png), region)
            }
            is SessionCommand.ReadActors -> SessionMessage.ActorsRead(command.id, onEventThread(actorReader::read) ?: throw noInstances())
            is SessionCommand.ReadGame -> SessionMessage.GameRead(command.id, onEventThread(game::describe) ?: throw noInstances())
            is SessionCommand.ShowStates -> {
                if (!onEventThread { stateDisplay.show(command.isShown) }) throw noInstances()
                SessionMessage.CommandDone(command.id)
            }
        }
    } catch (exception: CommandException) {
        SessionMessage.CommandFailed(command.id, exception.message.orEmpty())
    } catch (exception: Exception) {
        SessionMessage.CommandFailed(command.id, exception.message ?: exception.toString())
    } catch (error: Error) {
        // A class the game's Kubriko version lacks, say: Kubriko Creator would otherwise wait for an answer that never comes.
        SessionMessage.CommandFailed(command.id, error.toString())
    }

    /**
     * Presses [keyCodes] together on [source], holds them for [durationInMilliseconds], and releases them in reverse.
     */
    internal fun pressKeys(source: Component, keyCodes: List<Int>, durationInMilliseconds: Long) {
        keyCodes.forEach { onEventThread { dispatchKey(source, KeyEvent.KEY_PRESSED, it) } }
        sleep(durationInMilliseconds.coerceAtLeast(0))
        keyCodes.asReversed().forEach { onEventThread { dispatchKey(source, KeyEvent.KEY_RELEASED, it) } }
    }

    /**
     * Waits up to [FOCUS_TIMEOUT_IN_MILLISECONDS] for [isFocused], since focus arrives some time after it's requested and
     * Kubriko ignores keys while the window isn't focused.
     *
     * @return Whether the window has the focus.
     */
    internal fun awaitFocus(isFocused: () -> Boolean): Boolean {
        if (isFocused()) return true
        if (poll(FOCUS_TIMEOUT_IN_MILLISECONDS) { true.takeIf { isFocused() } } == null) return false
        // AWT knows about the focus a frame or two before Compose passes it on to Kubriko's StateManager.
        sleep(FOCUS_SETTLE_TIME_IN_MILLISECONDS)
        return true
    }

    /**
     * What [find] finds, checking again every [POLL_INTERVAL_IN_MILLISECONDS] for up to [timeoutInMilliseconds], or null.
     */
    internal fun <T : Any> poll(timeoutInMilliseconds: Long, find: () -> T?): T? {
        repeat((timeoutInMilliseconds / POLL_INTERVAL_IN_MILLISECONDS).toInt()) {
            sleep(POLL_INTERVAL_IN_MILLISECONDS)
            find()?.let { return it }
        }
        return null
    }

    /**
     * The game's window, waiting up to [WINDOW_TIMEOUT_IN_MILLISECONDS] for it, since a session reports that it started
     * before the game has opened it.
     */
    private fun requireWindow() = findWindow() ?: poll(WINDOW_TIMEOUT_IN_MILLISECONDS, findWindow) ?: throw CommandException("The game has no window yet.")

    private fun bringToFront(window: Window) {
        if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.APP_REQUEST_FOREGROUND)) {
            Desktop.getDesktop().requestForeground(true)
        }
        window.toFront()
        window.requestFocus()
    }

    private fun dispatchKey(source: Component, id: Int, keyCode: Int) {
        val event = KeyEvent(source, id, System.currentTimeMillis(), 0, keyCode, KeyEvent.CHAR_UNDEFINED)
        Toolkit.getDefaultToolkit().getAWTEventListeners(AWTEvent.KEY_EVENT_MASK).forEach { it.eventDispatched(event) }
    }

    private fun capture(window: Window, maximumWidth: Int) = grab(window).use { encode(it, maximumWidth) }

    private fun grab(window: Window): Image {
        val layer = window.descendants().filterIsInstance<SkiaLayer>().maxByOrNull { it.width * it.height }
            ?: throw CommandException("The game's window has nothing to capture.")
        return (layer.screenshot() ?: throw CommandException("The game hasn't drawn anything yet.")).use(Image::makeFromBitmap)
    }

    private fun encode(image: Image, maximumWidth: Int): ByteArray {
        val scale = (maximumWidth.toFloat() / image.width).coerceAtMost(1f)
        if (scale >= 1f) return image.toPng()
        val width = (image.width * scale).toInt().coerceAtLeast(1)
        val height = (image.height * scale).toInt().coerceAtLeast(1)
        return Surface.makeRasterN32Premul(width, height).use { surface ->
            surface.canvas.drawImageRect(image, Rect.makeWH(width.toFloat(), height.toFloat()))
            surface.makeImageSnapshot().use { it.toPng() }
        }
    }

    private fun Image.toPng() = encodeToData(EncodedImageFormat.PNG)?.use { it.bytes } ?: throw CommandException("The screenshot couldn't be encoded.")

    private fun <T> onEventThread(action: () -> T): T {
        if (EventQueue.isDispatchThread()) return action()
        var result: Result<T>? = null
        EventQueue.invokeAndWait { result = runCatching(action) }
        return checkNotNull(result).getOrThrow()
    }

    private fun noInstances() = CommandException("The game's CreatorEntryPoint doesn't report its Kubriko instances.")

    private class CommandException(message: String) : Exception(message)

    companion object {
        private const val WINDOW_TIMEOUT_IN_MILLISECONDS = 5000L
        private const val FOCUS_TIMEOUT_IN_MILLISECONDS = 2000L
        private const val POLL_INTERVAL_IN_MILLISECONDS = 20L
        private const val FOCUS_SETTLE_TIME_IN_MILLISECONDS = 100L
        private const val DRAW_SETTLE_TIME_IN_MILLISECONDS = 100L

        /**
         * The code of the `java.awt.event.KeyEvent` key called `VK_[name]`, or null if there is none.
         */
        internal fun keyCodeOf(name: String) = try {
            KeyEvent::class.java.getField("VK_${name.uppercase()}").getInt(null)
        } catch (_: NoSuchFieldException) {
            null
        }

        /**
         * Whether a Kubriko instance the game reports has Actors within its viewport, or null if it
         * reports none.
         */
        private fun hasGameActorsInView() = RunningGame.ofThisProcess.instances?.any { it.hasActorsInView() }

        /**
         * Where the Actors in view whose classes have one of the simple names [actorTypes] are in an image of the game's
         * window [imageSize] pixels large, in the first of the entry point's instances that has any, or null. Reads the
         * Actors' bounds, which their bodies compute when read, so it runs on the thread the game ticks on.
         */
        private fun locateGameActors(actorTypes: Set<String>, imageSize: IntSize) =
            RunningGame.ofThisProcess.instances?.firstNotNullOfOrNull { it.regionOf(actorTypes, imageSize) }

        private fun Kubriko.regionOf(actorTypes: Set<String>, imageSize: IntSize) = try {
            val viewport = get<ViewportManager>()
            val viewportSize = viewport.size.value
            ActorImageRegion.of(
                bounds = get<ActorManager>().visibleActorsWithinViewport.value
                    .filter { it::class.simpleName in actorTypes }
                    .mapNotNull { (it as? Positionable)?.body?.axisAlignedBoundingBox },
                viewTopLeft = viewport.topLeft.value,
                viewBottomRight = viewport.bottomRight.value,
                viewportSize = IntSize(viewportSize.width.toInt(), viewportSize.height.toInt()),
                imageSize = imageSize,
                alignment = (viewport.aspectRatioMode.value as? ViewportManager.AspectRatioMode.Fixed)?.alignment ?: Alignment.Center,
            )
        } catch (_: IllegalStateException) {
            null
        }

        private fun Kubriko.hasActorsInView() = try {
            get<ActorManager>().visibleActorsWithinViewport.value.isNotEmpty()
        } catch (_: IllegalStateException) {
            false
        }

        private fun findGameWindow() = Window.getWindows().filter { it.isShowing }.maxByOrNull { it.width * it.height }

        private fun Component.descendants(): Sequence<Component> = sequence {
            yield(this@descendants)
            if (this@descendants is Container) components.forEach { yieldAll(it.descendants()) }
        }
    }
}
