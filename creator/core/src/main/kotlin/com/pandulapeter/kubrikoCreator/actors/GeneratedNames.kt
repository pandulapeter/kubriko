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
 * The names of the files Kubriko Creator generates besides one per type, which no type may take.
 */
internal object GeneratedNames {
    const val ACTOR_TYPES = "GeneratedActorTypes"
    const val WIRING = "KubrikoWiring"
    const val SCENES = "GeneratedScenes"
    const val SCENE_SETTINGS = "SceneSettings"
    const val AUDIO = "GeneratedAudio"
    const val SPRITES = "GeneratedSprites"
    const val NAMED_ACTOR = "GeneratedNamedActor"
    const val OTHER_ACTOR = "GeneratedOtherActor"
    const val ACTOR_LISTS = "GeneratedActorLists"
    const val SIGHT = "GeneratedSight"
    const val MOVEMENT = "GeneratedMovement"

    val ALL = setOf(ACTOR_TYPES, WIRING, SCENES, SCENE_SETTINGS, AUDIO, SPRITES, NAMED_ACTOR, OTHER_ACTOR, ACTOR_LISTS, SIGHT, MOVEMENT)
}
