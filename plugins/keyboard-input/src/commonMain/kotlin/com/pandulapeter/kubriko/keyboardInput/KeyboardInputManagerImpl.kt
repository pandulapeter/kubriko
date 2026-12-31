/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.keyboardInput

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.ui.input.key.Key
import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.keyboardInput.implementation.KeyboardEventHandler
import com.pandulapeter.kubriko.keyboardInput.implementation.createKeyboardEventHandler
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.StateManager
import com.pandulapeter.kubriko.manager.actorsOfType
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.plus
import kotlin.concurrent.Volatile

internal class KeyboardInputManagerImpl(
    isLoggingEnabled: Boolean,
    instanceNameForLogging: String?,
) : KeyboardInputManager(isLoggingEnabled, instanceNameForLogging) {
    private val actorManager by manager<ActorManager>()
    private val stateManager by manager<StateManager>()
    private val heldKeys = HeldKeys()

    @Volatile
    private var keyboardEventHandler: KeyboardEventHandler? = null
    private val keyboardInputAwareActors by autoInitializingLazy {
        actorManager.actorsOfType<KeyboardInputAware>()
    }
    private var hasSentEmptySet = false

    override fun onInitialize(kubriko: Kubriko) {
        stateManager.isFocused
            .filterNot { it }
            .onEach { releaseAllActiveKeys() }
            .launchIn(scope + Dispatchers.Main)
    }

    @Composable
    override fun Composable(windowInsets: WindowInsets) {
        if (keyboardEventHandler?.isValid() == false) {
            keyboardEventHandler?.stopListening()
            keyboardEventHandler = null
            // The window that would have told of their release is gone.
            releaseAllActiveKeys()
        }
        if (keyboardEventHandler == null && isInitialized.value) {
            keyboardEventHandler = createKeyboardEventHandler(
                onKeyPressed = ::onKeyPressed,
                onKeyReleased = ::onKeyReleased,
                coroutineScope = scope,
            ).also { it.startListening() }
        }
    }

    override fun isKeyPressed(key: Key) = key in heldKeys

    override fun pressKey(key: Key) = onKeyPressed(key)

    override fun releaseKey(key: Key) = onKeyReleased(key)

    override fun onUpdate(deltaTimeInMilliseconds: Int) {
        val activeKeys = heldKeys.takeActive()
        if (activeKeys.isNotEmpty() && stateManager.isFocused.value) {
            hasSentEmptySet = false
            sendActiveKeys(activeKeys)
        } else if (!hasSentEmptySet) {
            hasSentEmptySet = true
            sendActiveKeys(persistentSetOf())
        }
    }

    /**
     * Indexed rather than with `forEach`, which would allocate an iterator on every tick a key is held.
     */
    private fun sendActiveKeys(activeKeys: ImmutableSet<Key>) {
        val actors = keyboardInputAwareActors.value
        for (index in actors.indices) {
            actors[index].handleActiveKeys(activeKeys)
        }
    }

    override fun onDispose() {
        keyboardEventHandler?.stopListening()
        keyboardEventHandler = null
    }

    internal fun onKeyPressed(key: Key) {
        if (key !in heldKeys && stateManager.isFocused.value) {
            keyboardInputAwareActors.value.forEach { it.onKeyPressed(key) }
            heldKeys.press(key)
        }
    }

    internal fun onKeyReleased(key: Key) {
        // Started first, so that a handler releasing the same key doesn't release it again, while isKeyPressed stays
        // true until every handler has been called.
        if (heldKeys.startRelease(key)) {
            try {
                keyboardInputAwareActors.value.forEach { it.onKeyReleased(key) }
            } finally {
                heldKeys.finishRelease(key)
            }
        }
    }

    internal fun releaseAllActiveKeys() {
        while (true) {
            onKeyReleased(heldKeys.firstActive ?: break)
        }
        heldKeys.forgetTaps()
    }
}
