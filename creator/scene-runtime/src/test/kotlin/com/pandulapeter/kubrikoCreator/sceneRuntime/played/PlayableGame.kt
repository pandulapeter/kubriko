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
import com.example.playable.generated.GeneratedProgress
import com.example.playable.generated.GeneratedScenes
import com.example.playable.generated.KubrikoWiring
import com.example.playable.generated.Wall
import com.pandulapeter.kubriko.actor.Actor
import com.pandulapeter.kubriko.gameTesting.GameTest
import com.pandulapeter.kubriko.gameTesting.gameTest
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.Manager
import com.pandulapeter.kubriko.sceneEditor.Editable
import com.pandulapeter.kubriko.sceneEditor.EditableMetadata
import com.pandulapeter.kubriko.types.SceneOffset
import kotlinx.coroutines.CancellationException
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random
import kotlin.test.assertTrue

/**
 * Plays the playable fixture's game (`:creator:fixture-playable`) without a window, with the Managers its `Game.kt`
 * would make and no Scene, so [block] places the Actors it is about; every random number of the Blocks comes from the
 * same seed each time. Its frames are [frameDurationInMilliseconds] long, and it starts loading [firstScene] as a game
 * does, if given one. It starts at once, unless its [isStorageAwaited], as a game that a viewport shows awaits it.
 *
 * @param metadata The Actor types its Scenes are read with ([WallReading]).
 * @param prepare What is done to the Managers before the game starts.
 */
internal fun playableGameTest(
    frameDurationInMilliseconds: Int = 16,
    firstScene: String? = null,
    isStorageAwaited: Boolean = false,
    metadata: List<EditableMetadata<*>> = GeneratedActorTypes.metadata,
    prepare: (List<Manager>) -> Unit = {},
    block: GameTest.() -> Unit,
) {
    KubrikoWiring.random = Random(RANDOM_SEED)
    val managers = KubrikoWiring.createManagers(firstScene = firstScene)
    if (!isStorageAwaited) managers.filterIsInstance<GeneratedProgress>().single().startWithoutStorage()
    prepare(managers)
    gameTest(
        EditableMetadata.newSerializationManagerInstance(*metadata.toTypedArray()),
        *managers.toTypedArray(),
        frameDurationInMilliseconds = frameDurationInMilliseconds,
        block = block,
    )
}

/**
 * Adds an Actor of the type whose [metadata] is given at [x], [y], as placing one in a Scene does, with the values the
 * type's Properties start with, and plays the frame it starts on.
 */
internal fun <T> GameTest.place(metadata: EditableMetadata<T>, x: Float = 0f, y: Float = 0f): T where T : Editable<T>, T : Actor =
    unplaced(metadata, x, y).also { placeTogether(it) }

/**
 * What [place] adds, to be added by the test itself.
 */
internal fun <T> unplaced(metadata: EditableMetadata<T>, x: Float = 0f, y: Float = 0f): T where T : Editable<T>, T : Actor =
    metadata.instantiate(SceneOffset(x.sceneUnit, y.sceneUnit)).restore()

/**
 * Adds [actors] and plays the frame they all start on.
 */
internal fun GameTest.placeTogether(vararg actors: Actor) {
    add(*actors)
    advanceFrames()
}

/**
 * Goes to the Scene called [name], as the Go to Scene Block does, and plays on until it is shown and its Actors have started. The file is read on another thread, in real time, so how many frames that takes
 * differs from run to run, and only the kit's own limit of real time bounds it.
 */
internal fun GameTest.goToScene(name: String) {
    manager<GeneratedScenes>().goTo(name)
    awaitScene(name)
}

/**
 * Plays on until the Scene [name] is shown and settled, however many frames that takes ([goToScene]).
 */
internal fun GameTest.awaitScene(name: String) {
    advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { manager<GeneratedScenes>().run { shownScene == name && isSceneSettled } }
}

/**
 * How the Scenes with a Wall are read: not until they no longer have to wait, so that a test tells how many frames that takes, and to an end
 * that isn't an ordinary failure, as a download breaking off on the web is.
 */
internal class WallReading {
    @Volatile
    var isWaiting = false

    @Volatile
    var isBroken = false

    /**
     * How many were begun.
     */
    val count = AtomicInteger()

    /**
     * What tells how many Scenes were asked for, so that one replaced by another stops waiting, many of which would keep the
     * threads Kubriko adds Actors on, and doesn't break off, which would count as missing.
     */
    @Volatile
    var loadCount: () -> Int = { 0 }

    val metadata: List<EditableMetadata<*>> = GeneratedActorTypes.metadata.map { if (it === Wall.metadata) walls() else it }

    private fun walls() = EditableMetadata(
        typeId = Wall.metadata.typeId,
        deserializeState = { state ->
            count.incrementAndGet()
            val load = loadCount()
            while (isWaiting && load == loadCount()) Thread.sleep(1)
            if (isBroken && load == loadCount()) throw CancellationException("The download broke off.")
            Wall.metadata.deserializeState(state)
        },
        instantiate = Wall.metadata.instantiate,
        type = Wall::class,
    )
}

/**
 * Plays on as the game is, and fails if its frames allocate a byte each: only for a game that would stay as it is for
 * thousands of frames, since Actors coming and going allocate.
 */
internal fun GameTest.assertNoFrameAllocates() {
    val allocatedBytes = measureAllocatedBytesPerFrame()
    assertTrue(allocatedBytes < 1.0, "A frame allocates $allocatedBytes bytes.")
}

private const val RANDOM_SEED = 1
