/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeStore
import java.io.File

/**
 * The project of [PlayableTypes], which the behavior tests play (`:creator:fixture-playable` compiles it, and
 * `:creator:scene-runtime`'s tests tick its classes): unlike [EveryBlockProject]'s, each of its types does one thing a
 * test can tell happened.
 */
object PlayableProject {
    const val PACKAGE_NAME = "com.example.playable"

    /**
     * Creates the project in [directory], which holds no project yet, and generates its code.
     */
    fun create(directory: File): BlockTypeStore {
        val store = FixtureProjectWriter.openProject(directory, PACKAGE_NAME)
        PlayableTypes.all.forEach(store::save)
        store.regenerateAll()
        return store
    }
}
