/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.manager

import com.pandulapeter.kubriko.actor.traits.Dynamic
import com.pandulapeter.kubriko.helpers.TickSource
import com.pandulapeter.kubriko.implementation.getDefaultFocusDebounce
import kotlinx.coroutines.flow.StateFlow

/**
 * Manages the global state of the game engine.
 * This includes tracking whether the game window is focused and whether the game loop is running.
 */
sealed class StateManager(
    isLoggingEnabled: Boolean,
    instanceNameForLogging: String?,
) : Manager(
    isLoggingEnabled = isLoggingEnabled,
    instanceNameForLogging = instanceNameForLogging,
    classNameForLogging = "StateManager",
) {
    /**
     * Whether the game window or viewport currently has focus.
     * The value is automatically updated by the engine.
     *
     * On Android and iOS it follows the app: it becomes false in the background, and while the system takes the input over
     * (the notification shade, Control Center, or the app switcher). The app's own dialogs, popups, and on-screen
     * keyboard don't change it, and neither does another app next to the game in split screen having the focus (where Android
     * doesn't tell the notification shade apart either). On desktop and the web it is the focus of the window or the page.
     *
     * With several `KubrikoViewport`s showing this instance, or others sharing this Manager, it is true while any of them
     * has focus. Becomes false when the last of them leaves composition, and follows the platform's focus again once one
     * is shown. An instance that has never been shown in a viewport (headless use) stays focused.
     */
    abstract val isFocused: StateFlow<Boolean>

    /**
     * Whether the game loop is currently running.
     * When false, [Dynamic] actors stop receiving updates (unless `shouldUpdateActorsWhileNotRunning` is set on the
     * [ActorManager]); Managers keep receiving `onUpdate` and should check this flag themselves where pausing matters.
     * The plugins' input and collision callbacks keep arriving while the game is paused, but not while it is unfocused with
     * the default [TickSource], which then stops ticking.
     * The value can be updated by the `updateIsRunning()` function,
     * but only for the focused state. If isFocused is false, isRunning
     * will always be false as well.
     *
     * See the `shouldUpdateActorsWhileNotRunning` property of [ActorManager].
     * See the `shouldPauseOnFocusLoss` parameter of [TickSource.viewportFrames].
     */
    abstract val isRunning: StateFlow<Boolean>

    /**
     * Starts or pauses the game loop.
     *
     * @param isRunning True to start the game, false to pause it.
     */
    abstract fun updateIsRunning(isRunning: Boolean)

    companion object {
        /**
         * Creates a new [StateManager] instance.
         *
         * @param shouldAutoStart Whether the game should start running immediately after initialization.
         * @param focusDebounce The delay in milliseconds before focus changes are applied. Android moves the focus to and
         * from the app's own dialogs with a short gap, which the default covers there, but a delay near zero shows as a focus loss.
         * @param isLoggingEnabled Whether to enable logging for this manager.
         * @param instanceNameForLogging Optional name for logging purposes.
         */
        fun newInstance(
            shouldAutoStart: Boolean = true,
            focusDebounce: Long = getDefaultFocusDebounce(),
            isLoggingEnabled: Boolean = false,
            instanceNameForLogging: String? = null,
        ): StateManager = StateManagerImpl(
            shouldAutoStart = shouldAutoStart,
            focusDebounce = focusDebounce,
            isLoggingEnabled = isLoggingEnabled,
            instanceNameForLogging = instanceNameForLogging,
        )
    }
}
