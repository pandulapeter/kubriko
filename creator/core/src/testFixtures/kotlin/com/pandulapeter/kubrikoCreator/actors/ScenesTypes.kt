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

import com.pandulapeter.kubrikoCreator.scenes.SceneActorEntry

/**
 * The types and the Scenes the behavior tests of loading Scenes play: going to one, and what an Actor of the Scene
 * before it can still do.
 */
object ScenesTypes {

    /**
     * Does nothing: the Actor the Scenes are made of, which tells by being there that its Scene was loaded.
     */
    val pebble = ActorTypeDefinition(name = "Pebble")

    val all: List<BlockTypeDefinition> = listOf(pebble)

    /**
     * The fixture's Scenes, by their names: [ARENA] and [FIELD] hold one [pebble] each, at different places.
     */
    val scenes: Map<String, List<SceneActorEntry>> = mapOf(
        ARENA to listOf(pebbleAt(x = ARENA_PEBBLE_X)),
        FIELD to listOf(pebbleAt(x = FIELD_PEBBLE_X)),
    )

    private fun pebbleAt(x: Float) = SceneActorEntry(typeId = pebble.name, state = """{"body":{"position":{"x":$x,"y":0.0}}}""", id = "pebble")

    const val ARENA = "Arena"
    const val FIELD = "Field"
    const val ARENA_PEBBLE_X = 10f
    const val FIELD_PEBBLE_X = 20f
}
