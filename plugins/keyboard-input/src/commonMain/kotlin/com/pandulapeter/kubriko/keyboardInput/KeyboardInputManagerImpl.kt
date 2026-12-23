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
import kotlinx.collections.immutable.toImmutableSet
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.filterNot
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.plus

internal class KeyboardInputManagerImpl(
    isLoggingEnabled: Boolean,
    instanceNameForLogging: String?,
) : KeyboardInputManager(isLoggingEnabled, instanceNameForLogging) {
    private val actorManager by manager<ActorManager>()
    private val stateManager by manager<StateManager>()
    private var activeKeysCache = mutableSetOf<Key>()
    private val heldKeyCodes = HeldKeyCodes()
    /**
     * Keys pressed since the previous tick. Discrete onKeyPressed/onKeyReleased callbacks fire off-tick
     * and are never lost, but a key tapped and released entirely between two ticks (common at low frame
     * rates) would otherwise never appear in the per-tick handleActiveKeys snapshot. This latch surfaces
     * such a key for exactly one tick. Cleared at the end of every onUpdate.
     */
    private val keysPressedSinceLastSnapshot = mutableSetOf<Key>()
    private var activeKeysSnapshot: ImmutableSet<Key> = persistentSetOf()
    private var isActiveKeysDirty = false
    private var keyboardEventHandler: KeyboardEventHandler? = null
    private val keyboardInputAwareActors by autoInitializingLazy {
        actorManager.actorsOfType<KeyboardInputAware>()
    }
    private var hasSentEmptyMap = false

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

    override fun isKeyPressed(key: Key) = key in heldKeyCodes

    override fun pressKey(key: Key) = onKeyPressed(key)

    override fun releaseKey(key: Key) = onKeyReleased(key)

    override fun onUpdate(deltaTimeInMilliseconds: Int) {
        val hasLatchedKeys = keysPressedSinceLastSnapshot.isNotEmpty()
        if (isActiveKeysDirty) {
            activeKeysSnapshot = buildActiveKeysSnapshot()
            // When the snapshot exists only to surface latch-only keys (already released), force a rebuild
            // next tick so they are dropped once they have been observed for one tick.
            isActiveKeysDirty = hasLatchedKeys && !activeKeysCache.containsAll(keysPressedSinceLastSnapshot)
        }
        if ((activeKeysCache.isNotEmpty() || hasLatchedKeys) && stateManager.isFocused.value) {
            hasSentEmptyMap = false
            sendActiveKeys()
        } else {
            if (!hasSentEmptyMap) {
                hasSentEmptyMap = true
                sendActiveKeys()
            }
        }
        keysPressedSinceLastSnapshot.clear()
    }

    /**
     * Indexed rather than with `forEach`, which would allocate an iterator on every tick a key is held.
     */
    private fun sendActiveKeys() {
        val actors = keyboardInputAwareActors.value
        for (index in actors.indices) {
            actors[index].handleActiveKeys(activeKeysSnapshot)
        }
    }

    private fun buildActiveKeysSnapshot(): ImmutableSet<Key> {
        if (keysPressedSinceLastSnapshot.isEmpty() || activeKeysCache.containsAll(keysPressedSinceLastSnapshot)) {
            return activeKeysCache.toImmutableSet()
        }
        // A key was tapped (pressed and released) between two ticks; surface it alongside the held keys
        // so per-tick polling via handleActiveKeys observes it once. Allocates only on this rare path.
        val union = HashSet<Key>(activeKeysCache.size + keysPressedSinceLastSnapshot.size)
        union.addAll(activeKeysCache)
        union.addAll(keysPressedSinceLastSnapshot)
        return union.toImmutableSet()
    }

    override fun onDispose() {
        keyboardEventHandler?.stopListening()
        keyboardEventHandler = null
    }

    internal fun onKeyPressed(key: Key) {
        if (key !in heldKeyCodes && stateManager.isFocused.value) {
            keyboardInputAwareActors.value.forEach { it.onKeyPressed(key) }
            activeKeysCache.add(key)
            heldKeyCodes.add(key)
            keysPressedSinceLastSnapshot.add(key)
            isActiveKeysDirty = true
        }
    }

    internal fun onKeyReleased(key: Key) {
        // Taken out first, so that a handler releasing the same key doesn't release it again, while isKeyPressed stays
        // true until every handler has been called.
        if (activeKeysCache.remove(key)) {
            try {
                keyboardInputAwareActors.value.forEach { it.onKeyReleased(key) }
            } finally {
                heldKeyCodes.remove(key)
                isActiveKeysDirty = true
            }
        }
    }

    internal fun releaseAllActiveKeys() {
        while (true) {
            onKeyReleased(activeKeysCache.firstOrNull() ?: break)
        }
        keysPressedSinceLastSnapshot.clear()
    }
}
