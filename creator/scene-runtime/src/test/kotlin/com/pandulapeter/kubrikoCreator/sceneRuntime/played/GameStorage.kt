/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.played

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Composer
import androidx.compose.runtime.currentComposer
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.unit.Density
import com.example.playable.generated.GeneratedProgress
import com.pandulapeter.kubriko.gameTesting.GameTest
import com.pandulapeter.kubriko.manager.Manager
import com.pandulapeter.kubriko.persistence.PersistenceManager
import java.lang.reflect.Method
import java.util.prefs.Preferences

/**
 * What the playable game's storage holds from run to run, kept in memory ([InMemoryPreferencesFactory]).
 */
internal object GameStorage {
    private val COMPOSABLE: Method = Manager::class.java.getDeclaredMethod("Composable", WindowInsets::class.java, Composer::class.java, Int::class.java).apply { isAccessible = true }
    private val KEYS = List(16) { "generated.save.$it" }
    private val preferences: InMemoryPreferences
        get() = Preferences.userRoot().node("com.example.playable") as? InMemoryPreferences ?: error("The tests may never write into the user's own preferences.")

    fun clear() = preferences.clear()

    /**
     * Makes [change] to every part of the saved games.
     */
    fun change(change: (String) -> String) = KEYS.forEach { key -> preferences.put(key, change(preferences.get(key, ""))) }

    /**
     * Shows what the storage's Manager and the one saving the game compose while [block] plays, which is what opens the storage. It is
     * read, on another thread, before any frame of [block].
     */
    fun GameTest.show(block: () -> Unit) {
        val written = preferences.writtenKeys.apply { clear() }
        val scene = ImageComposeScene(width = 10, height = 10, density = Density(1f)) {
            Composed(manager<PersistenceManager>())
            Composed(manager<GeneratedProgress>())
        }
        try {
            scene.render()
            while (!written.containsAll(KEYS)) Thread.sleep(1)
            block()
        } finally {
            scene.close()
        }
    }

    /**
     * What [manager] composes in a viewport, without one: a game whose viewport is gone would count as not being focused.
     */
    @Composable
    private fun Composed(manager: Manager) {
        COMPOSABLE.invoke(manager, WindowInsets(0, 0, 0, 0), currentComposer, 0)
    }
}
