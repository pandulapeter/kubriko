/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.gameBlockysJourney.implementation.managers

import com.pandulapeter.kubriko.audioPlayback.SoundManager
import com.pandulapeter.kubriko.manager.StateManager
import com.pandulapeter.kubriko.persistence.PersistenceManager
import com.pandulapeter.kubriko.testFixtures.RecordingMusicPlayer
import com.pandulapeter.kubriko.testFixtures.awaitCondition
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import kotlin.test.Test

class AudioManagerTest {

    @Test
    fun theMusicPlaysWhileItIsWanted() {
        val musicPlayer = RecordingMusicPlayer()
        val stateManager = StateManager.newInstance()
        val persistenceManager = PersistenceManager.newInstance(fileName = "kubrikoBlockysJourneyTest")
        val userPreferencesManager = UserPreferencesManager(persistenceManager)
        val audioManager = AudioManager(stateManager, userPreferencesManager, webRootPathName = "")
        newManualKubriko(
            musicPlayer.musicManager,
            SoundManager.newInstance(),
            stateManager,
            persistenceManager,
            userPreferencesManager,
            audioManager,
        ).use {
            awaitCondition { musicPlayer.playingUris.size == 1 }

            audioManager.setMusicWanted(false)
            awaitCondition { musicPlayer.playingUris.isEmpty() }

            audioManager.setMusicWanted(true)
            awaitCondition { musicPlayer.playingUris.size == 1 }
        }
    }
}
