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

import com.example.village.generated.GeneratedActorTypes
import com.example.village.generated.GeneratedProgress
import com.example.village.generated.GeneratedScenes
import com.example.village.generated.KubrikoWiring
import com.example.village.generated.Village
import com.pandulapeter.kubriko.gameTesting.GameTest
import com.pandulapeter.kubriko.gameTesting.gameTest
import com.pandulapeter.kubriko.sceneEditor.EditableMetadata
import kotlin.random.Random

/**
 * Plays the Village (`:creator:fixture-village`) without a window as its `Game.kt` starts it, from its Scene being there,
 * with the same random numbers each time. Its hours go by while the Scene loads, in real time, so [block] always starts
 * as it turns 8 o'clock. It may take [timeoutInMilliseconds] of real time.
 */
internal fun villageGameTest(timeoutInMilliseconds: Long = 10_000, block: GameTest.() -> Unit) {
    KubrikoWiring.random = Random(1)
    val managers = KubrikoWiring.createManagers(firstScene = SCENE)
    managers.filterIsInstance<GeneratedProgress>().single().startWithoutStorage()
    gameTest(
        EditableMetadata.newSerializationManagerInstance(*GeneratedActorTypes.metadata.toTypedArray()),
        *managers.toTypedArray(),
        timeoutInMilliseconds = timeoutInMilliseconds,
    ) {
        advanceUntil(timeoutInMilliseconds = Long.MAX_VALUE) { manager<GeneratedScenes>().shownScene == SCENE }
        val village = manager<Village>()
        village.hour = STARTING_HOUR - 1f
        advanceUntil { village.hour == STARTING_HOUR }
        block()
    }
}

private const val SCENE = "main"
private const val STARTING_HOUR = 8f
