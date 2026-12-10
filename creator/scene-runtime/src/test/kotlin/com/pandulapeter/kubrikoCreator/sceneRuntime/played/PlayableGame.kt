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

import com.example.playable.generated.GeneratedActorTypes
import com.example.playable.generated.KubrikoWiring
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.gameTesting.GameTest
import com.pandulapeter.kubriko.gameTesting.gameTest
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.sceneEditor.Editable
import com.pandulapeter.kubriko.sceneEditor.EditableMetadata
import com.pandulapeter.kubriko.types.SceneOffset
import kotlin.random.Random
import kotlin.test.assertTrue

/**
 * Plays the playable fixture's game (`:creator:fixture-playable`) without a window, with the Managers its `Game.kt`
 * would make and no Scene, so [block] places the Actors it is about; every random number of the Blocks comes from the
 * same seed each time. Its frames are [frameDurationInMilliseconds] long.
 */
internal fun playableGameTest(frameDurationInMilliseconds: Int = 16, block: GameTest.() -> Unit) {
    KubrikoWiring.random = Random(RANDOM_SEED)
    gameTest(
        EditableMetadata.newSerializationManagerInstance(*GeneratedActorTypes.metadata.toTypedArray()),
        *KubrikoWiring.createManagers().toTypedArray(),
        frameDurationInMilliseconds = frameDurationInMilliseconds,
        block = block,
    )
}

/**
 * Adds an Actor of the type whose [metadata] is given at [x], [y], as placing one in a Scene does, with the values the
 * type's Properties start with.
 */
internal fun <T> GameTest.place(metadata: EditableMetadata<T>, x: Float = 0f, y: Float = 0f): T where T : Editable<T>, T : Actor =
    metadata.instantiate(SceneOffset(x.sceneUnit, y.sceneUnit)).restore().also { add(it) }

/**
 * Plays on as the game is, and fails if its frames allocate a byte each: only for a game that would stay as it is for
 * thousands of frames, since Actors coming and going allocate.
 */
internal fun GameTest.assertNoFrameAllocates() {
    val allocatedBytes = measureAllocatedBytesPerFrame()
    assertTrue(allocatedBytes < 1.0, "A frame allocates $allocatedBytes bytes.")
}

private const val RANDOM_SEED = 1
