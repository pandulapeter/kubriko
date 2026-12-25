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

/**
 * Where a game Kubriko Creator plays starts, in place of its beginning.
 *
 * @param scene The Scene it starts with instead of its first one, or null for that.
 * @param beat The beat its story starts at, with the facts as [EventDefinition.startingFacts] has them, or null for the first.
 */
public data class GameStart(
    val scene: String? = null,
    val beat: String? = null,
) {
    /**
     * What the game's entry points read of it, on every platform, each by its name.
     */
    public val properties: Map<String, String>
        get() = listOfNotNull(
            scene?.let { FIRST_SCENE_PROPERTY to it },
            beat?.let { FIRST_BEAT_PROPERTY to it },
        ).toMap()

    public companion object {
        public const val FIRST_SCENE_PROPERTY: String = "kubriko.creator.scene"
        public const val FIRST_BEAT_PROPERTY: String = "kubriko.creator.beat"
    }
}
