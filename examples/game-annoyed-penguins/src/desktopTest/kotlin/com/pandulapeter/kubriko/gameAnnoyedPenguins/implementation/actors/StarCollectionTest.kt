/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.gameAnnoyedPenguins.implementation.actors

import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.audioPlayback.MusicManager
import com.pandulapeter.kubriko.audioPlayback.SoundManager
import com.pandulapeter.kubriko.collision.CollisionManager
import com.pandulapeter.kubriko.gameAnnoyedPenguins.implementation.actors.slingshot.ActiveFakePenguin
import com.pandulapeter.kubriko.gameAnnoyedPenguins.implementation.managers.AudioManager
import com.pandulapeter.kubriko.gameAnnoyedPenguins.implementation.managers.GameplayManager
import com.pandulapeter.kubriko.gameAnnoyedPenguins.implementation.managers.UserPreferencesManager
import com.pandulapeter.kubriko.gameTesting.gameTest
import com.pandulapeter.kubriko.helpers.extensions.length
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.ActorManager
import com.pandulapeter.kubriko.manager.StateManager
import com.pandulapeter.kubriko.persistence.PersistenceManager
import com.pandulapeter.kubriko.physics.PhysicsManager
import com.pandulapeter.kubriko.sceneEditor.EditableMetadata
import com.pandulapeter.kubriko.sprites.SpriteManager
import com.pandulapeter.kubriko.testFixtures.awaitCondition
import com.pandulapeter.kubriko.testFixtures.registerSkiaGraphics
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize
import com.pandulapeter.kubriko.types.SceneUnit
import kotlin.test.Test
import kotlin.test.assertEquals

class StarCollectionTest {

    /** Six physics steps, at about ten frames a second. */
    private val frameDuration = 96

    @Test
    fun aPenguinCollectsAStarItFliesPastBetweenTwoFrames() {
        registerSkiaGraphics()
        val positions = mutableListOf<SceneOffset>()
        launchPenguin { position, _ -> positions.add(position) }
        val (before, after) = positions.zipWithNext().first { (before, after) -> (after - before).length() > 340.sceneUnit }

        var collectedStars = 0
        launchPenguin(starPosition = (before + after) / 2) { _, count -> collectedStars = count }

        assertEquals(1, collectedStars)
    }

    /** Launches a penguin as hard as the slingshot can, straight to the right, and reports on each of its first frames. */
    private fun launchPenguin(starPosition: SceneOffset? = null, onFrame: (position: SceneOffset, collectedStars: Int) -> Unit) {
        val persistenceManager = PersistenceManager.newInstance(fileName = "kubrikoAnnoyedPenguinsTest")
        val userPreferencesManager = UserPreferencesManager(persistenceManager)
        val stateManager = StateManager.newInstance()
        val gameplayManager = GameplayManager()
        gameTest(
            ActorManager.newInstance(shouldPutFarAwayActorsToSleep = false),
            stateManager,
            persistenceManager,
            userPreferencesManager,
            MusicManager.newInstance(),
            SoundManager.newInstance(),
            SpriteManager.newInstance(),
            CollisionManager.newInstance(),
            PhysicsManager.newInstance(),
            AudioManager(isForSceneEditor = true, userPreferencesManager = userPreferencesManager, webRootPathName = ""),
            EditableMetadata.newSerializationManagerInstance(EditableMetadata.create<Star, Star.State>(typeId = "Star") { starState(it) }),
            gameplayManager,
            frameDurationInMilliseconds = frameDuration,
        ) {
            // With no level chosen, the scene is cleared and paused first.
            awaitCondition { !stateManager.isRunning.value }
            stateManager.updateIsRunning(true)
            starPosition?.let { add(starState(it).restore()) }
            val penguin = Penguin(
                initialPosition = SceneOffset.Zero,
                impulseOrigin = SceneOffset(ActiveFakePenguin.maximumRadius, SceneUnit.Zero),
            )
            add(penguin)
            awaitCondition {
                advanceFrames()
                penguin.body.position != SceneOffset.Zero
            }
            repeat(4) {
                onFrame(penguin.body.position, gameplayManager.collectedStarCount.value)
                advanceFrames()
            }
        }
    }

    private fun starState(position: SceneOffset) = Star.State(
        body = BoxBody(initialPosition = position, initialSize = SceneSize(256.sceneUnit, 256.sceneUnit)),
    )
}
