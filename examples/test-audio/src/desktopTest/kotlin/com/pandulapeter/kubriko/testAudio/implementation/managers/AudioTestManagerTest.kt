/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.testAudio.implementation.managers

import com.pandulapeter.kubriko.testFixtures.ManualKubriko
import com.pandulapeter.kubriko.testFixtures.RecordingMusicPlayer
import com.pandulapeter.kubriko.testFixtures.awaitCondition
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class AudioTestManagerTest {
    private val musicPlayer = RecordingMusicPlayer()
    private val audioTestManager = AudioTestManager(webRootPathName = "")
    private val track1Uri = audioTestManager.track1Uri
    private val track2Uri = audioTestManager.track2Uri
    private lateinit var kubriko: ManualKubriko

    private fun start() {
        kubriko = newManualKubriko(musicPlayer.musicManager, audioTestManager)
    }

    @AfterTest
    fun tearDown() = kubriko.dispose()

    private fun play(uri: String) = audioTestManager.togglePlayback(uri, isPlaying = false, shouldLoop = true)

    @Test
    fun onlyTheTrackThatPlayedContinuesOnceMusicIsWantedAgain() {
        start()
        play(track1Uri)
        play(track2Uri)
        kubriko.tickUntil { musicPlayer.playingUris == setOf(track1Uri, track2Uri) }
        kubriko.tick()
        audioTestManager.togglePlayback(track1Uri, isPlaying = true, shouldLoop = true)

        audioTestManager.setMusicWanted(false)
        awaitCondition { musicPlayer.playingUris.isEmpty() }
        audioTestManager.setMusicWanted(true)
        awaitCondition { track2Uri in musicPlayer.playingUris }

        assertEquals(setOf(track2Uri), musicPlayer.playingUris)
    }

    @Test
    fun aTrackThatIsStillStartingWaitsUntilMusicIsWantedAgain() {
        musicPlayer.holdLoading(track1Uri)
        start()
        play(track2Uri)
        play(track1Uri)
        kubriko.tickUntil { track2Uri in musicPlayer.playingUris }

        audioTestManager.setMusicWanted(false)
        awaitCondition { musicPlayer.playingUris.isEmpty() }
        musicPlayer.finishLoading(track1Uri)
        musicPlayer.musicManager.play(OTHER_URI)
        awaitCondition { OTHER_URI in musicPlayer.playingUris }
        assertEquals(setOf(OTHER_URI), musicPlayer.playingUris)

        audioTestManager.setMusicWanted(true)
        awaitCondition { musicPlayer.playingUris == setOf(OTHER_URI, track1Uri, track2Uri) }
    }

    private companion object {
        const val OTHER_URI = "other.mp3"
    }
}
