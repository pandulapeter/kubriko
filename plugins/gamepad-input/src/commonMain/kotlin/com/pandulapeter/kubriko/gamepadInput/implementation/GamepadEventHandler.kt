/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.gamepadInput.implementation

import androidx.compose.runtime.Composable
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers

/**
 * The platform side of the plugin. Implementations keep the array they were handed in [startListening] and fill
 * it with the current values of every gamepad slot, either from platform callbacks as they arrive or during
 * [poll], which is called on every tick, from the thread that drives the game loop, and in between while the ticks are far apart,
 * on the [pollingDispatcher], but never twice at once.
 */
internal interface GamepadEventHandler {

    /** Whether the values only change in [poll]. */
    val isPolled get() = true

    /** Where [poll] is called between the ticks. */
    val pollingDispatcher: CoroutineDispatcher get() = Dispatchers.Default

    /**
     * Whether [poll] may be called on this thread. A tick on one where it may not makes do with what the polls on the
     * [pollingDispatcher] find, which then don't wait for the ticks to be far apart.
     */
    val isPollableHere: Boolean get() = true

    @Composable
    fun isValid(): Boolean

    fun startListening(gamepads: Array<RawGamepadState>)

    fun stopListening()

    fun poll()

    /**
     * Called on the main thread once the game has lost the focus, right before the manager releases every input, as a tick may
     * come before the first poll once the focus is back. What else a platform knows of the inputs is to be forgotten here, and a
     * poll still running on another thread waited for.
     */
    fun onFocusLost() = Unit
}

@Composable
internal expect fun createGamepadEventHandler(): GamepadEventHandler
