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

import androidx.compose.ui.geometry.Size
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.helpers.TickSource
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.manager.Manager
import com.pandulapeter.kubriko.manager.ViewportManager
import java.awt.EventQueue
import java.util.concurrent.atomic.AtomicReference

/**
 * Plays a game made of [managers] without a window, as [block] tells it to, and disposes it afterwards: see [GameTest].
 *
 * The game starts on a manual tick, with nothing pressed and its first frame not yet played, in a viewport [viewportSize]
 * big, so that the camera's edges are where they would be on a screen that size. [block] runs on a thread of its own,
 * which fails the test, reporting where that thread was, if it takes more than [timeoutInMilliseconds] of real time: a
 * game stuck in a loop fails rather than hangs, and the game is disposed once its thread gets out of the loop, if it ever
 * does. Whatever [block] or the disposal throws is thrown here. Can't be called on the event dispatch thread, which the
 * game's main dispatcher runs on.
 *
 * @param managers The game's Managers, as passed to [Kubriko.newInstance].
 * @param viewportSize The size of the viewport the game is played in, in pixels.
 * @param frameDurationInMilliseconds How long a frame is when time advances.
 * @param timeoutInMilliseconds How long [block] may take, in real time.
 */
fun gameTest(
    vararg managers: Manager,
    viewportSize: Size = Size(1920f, 1080f),
    frameDurationInMilliseconds: Int = 16,
    timeoutInMilliseconds: Long = 10_000,
    block: GameTest.() -> Unit,
) {
    require(frameDurationInMilliseconds > 0) { "A frame has to last longer than zero milliseconds." }
    check(!EventQueue.isDispatchThread()) {
        "A game test can't run on the event dispatch thread, which the game's main dispatcher is: call it from another thread."
    }
    val failure = AtomicReference<Throwable?>()
    val thread = Thread({
        var kubriko: Kubriko? = null
        try {
            val tickSource = TickSource.manual()
            kubriko = Kubriko.newInstance(*managers, tickSource = tickSource)
            kubriko.get<ViewportManager>().setHeadlessSize(viewportSize)
            tickSource.start()
            GameTest(kubriko, tickSource, frameDurationInMilliseconds).block()
        } catch (throwable: Throwable) {
            failure.set(throwable)
        } finally {
            try {
                kubriko?.dispose()
            } catch (throwable: Throwable) {
                failure.get()?.addSuppressed(throwable) ?: failure.set(throwable)
            }
        }
    }, THREAD_NAME)
    thread.isDaemon = true
    thread.start()
    thread.join(timeoutInMilliseconds)
    if (thread.isAlive) {
        val timeout = AssertionError("The game test didn't finish within $timeoutInMilliseconds ms. Where it was is the stack trace below.")
        timeout.stackTrace = thread.stackTrace
        thread.interrupt()
        throw timeout
    }
    failure.get()?.let { throw it }
}

private const val THREAD_NAME = "Kubriko game test"
