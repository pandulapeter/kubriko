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

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * A project's loaded classes, counted by who uses them, and closed once nobody does. Creating it is the first hold on
 * them. Any thread may [retain] and [release] them.
 *
 * @param closeScope Where they are closed, which has to outlive everything that holds them.
 * @param ioDispatcher Runs [close], which deletes files.
 * @param close Releases the classes.
 */
public class SceneClasses(
    private val closeScope: CoroutineScope,
    private val ioDispatcher: CoroutineDispatcher,
    private val close: () -> Unit,
) {
    private var holds = 1

    /**
     * Keeps the classes from being closed until a [release] of its own; false if everyone had released them already, after
     * which they can't be used any more.
     */
    @Synchronized
    public fun retain(): Boolean = (holds > 0).also { isHeld -> if (isHeld) holds++ }

    /**
     * Gives back one hold. The last one closes the classes, a few seconds later: disposing a Kubriko instance doesn't wait
     * for the project's code still running on other threads, which may load more of them meanwhile.
     */
    public fun release() {
        val isLast = synchronized(this) {
            check(holds > 0) { "The classes were released more often than they were held." }
            --holds == 0
        }
        if (isLast) {
            closeScope.launch(ioDispatcher) {
                delay(CLOSE_DELAY_IN_MILLISECONDS)
                close()
            }
        }
    }

    private companion object {
        const val CLOSE_DELAY_IN_MILLISECONDS = 5_000L
    }
}
