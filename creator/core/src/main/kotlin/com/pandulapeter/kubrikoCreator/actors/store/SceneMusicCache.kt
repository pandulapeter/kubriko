/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.store

import com.pandulapeter.kubrikoCreator.scenes.SceneSettingsState
import java.io.File

/**
 * The music of each Scene file, kept by its length and modification time, since reading a large Scene costs more than
 * generating the code.
 */
internal class SceneMusicCache {
    private val musicByScene = HashMap<File, SceneMusic>()

    private class SceneMusic(val length: Long, val lastModified: Long, val music: String?)

    /**
     * The music of every Scene in [directory] that has some.
     */
    fun musicIn(directory: File): Set<String> {
        val scenes = directory
            .walkTopDown()
            .filter { it.isFile && it.extension == "json" }
            .toSet()
        musicByScene.keys.retainAll(scenes)
        return scenes.mapNotNullTo(mutableSetOf()) { file ->
            val length = file.length()
            val lastModified = file.lastModified()
            val known = musicByScene[file]?.takeIf { it.length == length && it.lastModified == lastModified }
            (known ?: SceneMusic(length, lastModified, SceneSettingsState.musicOf(file.readText())).also { musicByScene[file] = it }).music
        }
    }
}
