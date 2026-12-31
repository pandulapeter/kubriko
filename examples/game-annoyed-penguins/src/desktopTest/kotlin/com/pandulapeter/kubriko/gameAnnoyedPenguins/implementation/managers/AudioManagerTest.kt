/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.gameAnnoyedPenguins.implementation.managers

import com.pandulapeter.kubriko.audioPlayback.SoundManager
import com.pandulapeter.kubriko.persistence.PersistenceManager
import com.pandulapeter.kubriko.testFixtures.RecordingMusicPlayer
import com.pandulapeter.kubriko.testFixtures.awaitCondition
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import kotlin.test.Test

class AudioManagerTest {

    @Test
    fun theMusicAndTheStretchingSoundPlayWhileMusicIsWanted() {
        val musicPlayer = RecordingMusicPlayer()
        val persistenceManager = PersistenceManager.newInstance(fileName = "kubrikoAnnoyedPenguinsTest")
        val userPreferencesManager = UserPreferencesManager(persistenceManager)
        val audioManager = AudioManager(isForSceneEditor = false, userPreferencesManager, webRootPathName = "")
        newManualKubriko(
            musicPlayer.musicManager,
            SoundManager.newInstance(),
            persistenceManager,
            userPreferencesManager,
            audioManager,
        ).use {
            awaitCondition { musicPlayer.playingUris.size == 1 }
            audioManager.setShouldPlayStretchingSoundEffect(true)
            awaitCondition { musicPlayer.playingUris.size == 2 }

            audioManager.setMusicWanted(false)
            awaitCondition { musicPlayer.playingUris.isEmpty() }

            audioManager.setMusicWanted(true)
            awaitCondition { musicPlayer.playingUris.size == 2 }
        }
    }
}
