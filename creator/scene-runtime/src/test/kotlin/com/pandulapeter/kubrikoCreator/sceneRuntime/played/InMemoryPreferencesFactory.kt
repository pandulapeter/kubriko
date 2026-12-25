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

import java.util.prefs.Preferences
import java.util.prefs.PreferencesFactory

/**
 * What the Java Virtual Machine of these tests keeps preferences with, as their Gradle task tells it, so that a game a test shows
 * never reads or writes the user's.
 */
class InMemoryPreferencesFactory : PreferencesFactory {
    override fun systemRoot(): Preferences = system

    override fun userRoot(): Preferences = user

    private companion object {
        val system = InMemoryPreferences(parent = null, name = "")
        val user = InMemoryPreferences(parent = null, name = "")
    }
}
