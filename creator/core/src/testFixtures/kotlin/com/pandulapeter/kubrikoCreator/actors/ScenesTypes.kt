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

    /**
     * Sends [HEARD] to everyone from its added Event, which goes out on the next frame.
     */
    val herald = ActorTypeDefinition(
        name = "Herald",
        events = listOf(EventDefinition(EventType.ADDED_TO_SCENE, blocks = listOf(BlockDefinition.SendEvent(HEARD)))),
    )

    /**
     * Counts the [HEARD]s it receives (`heard`) and the [herald]s removed while their Scene plays (`heraldsRemoved`).
     */
    val heralds = ManagerTypeDefinition(
        name = "Heralds",
        properties = listOf(PropertyDefinition.Number("heard"), PropertyDefinition.Number("heraldsRemoved")),
        events = listOf(
            EventDefinition(EventType.CUSTOM_EVENT, customEvent = HEARD, blocks = listOf(BlockDefinition.ChangeNumber("heard"))),
            EventDefinition(EventType.ACTOR_REMOVED, otherActorType = herald.name, blocks = listOf(BlockDefinition.ChangeNumber("heraldsRemoved"))),
        ),
    )

    /**
     * Goes to [APPEARING], which no file of the fixture is, on every frame.
     */
    val finder = ActorTypeDefinition(
        name = "Finder",
        events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.GoToScene(APPEARING)))),
    )

    val all: List<BlockTypeDefinition> = listOf(pebble, herald, heralds, finder)

    val customEvents: List<CustomEventDefinition> = listOf(CustomEventDefinition(HEARD))

    /**
     * The fixture's Scenes, by their names: [ARENA] and [FIELD] hold one [pebble] each, at different places.
     */
    val scenes: Map<String, List<SceneActorEntry>> = mapOf(
        ARENA to listOf(pebbleAt(x = ARENA_PEBBLE_X)),
        FIELD to listOf(pebbleAt(x = FIELD_PEBBLE_X)),
    )

    private fun pebbleAt(x: Float) = SceneActorEntry(typeId = pebble.name, state = """{"body":{"position":{"x":$x,"y":0.0}}}""", id = "pebble")

    const val HEARD = "Heard"

    /**
     * A Scene no file of the fixture is, which a test writes while the game runs.
     */
    const val APPEARING = "Appearing"
    const val ARENA = "Arena"
    const val FIELD = "Field"
    const val ARENA_PEBBLE_X = 10f
    const val FIELD_PEBBLE_X = 20f
}
