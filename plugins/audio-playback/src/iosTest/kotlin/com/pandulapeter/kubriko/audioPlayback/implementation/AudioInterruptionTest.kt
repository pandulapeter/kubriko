/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.audioPlayback.implementation

import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.audioPlayback.MusicManagerImpl
import com.pandulapeter.kubriko.helpers.TickSource
import platform.AVFAudio.AVAudioSessionInterruptionNotification
import platform.AVFAudio.AVAudioSessionInterruptionOptionKey
import platform.AVFAudio.AVAudioSessionInterruptionOptionShouldResume
import platform.AVFAudio.AVAudioSessionInterruptionTypeBegan
import platform.AVFAudio.AVAudioSessionInterruptionTypeEnded
import platform.AVFAudio.AVAudioSessionInterruptionTypeKey
import platform.AVFAudio.AVAudioSessionInterruptionWasSuspendedKey
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSNumber
import platform.Foundation.numberWithUnsignedLong
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Posts the notifications of the system, which pauses the players itself as an interruption begins. */
class AudioInterruptionTest {
    private val audioPlayers = mutableMapOf<String, FakeAudioPlayer>()
    private val musicManager = MusicManagerImpl(
        isLoggingEnabled = false,
        instanceNameForLogging = null,
        initialMusicPlayer = InterruptibleMusicPlayer { uri -> FakeAudioPlayer(uri).also { audioPlayers[uri] = it } },
    )
    private val tickSource = TickSource.manual()
    private val kubriko = Kubriko.newInstance(musicManager, tickSource = tickSource)
    private val uri = silentAudioFile(durationInMilliseconds = 100)
    private val audioPlayer get() = audioPlayers.getValue(uri)

    @BeforeTest
    fun setUp() = tickSource.start()

    @AfterTest
    fun tearDown() = kubriko.dispose()

    private fun play(shouldLoop: Boolean = true) {
        musicManager.play(uri, shouldLoop = shouldLoop)
        awaitUntil("The music never started") { audioPlayers[uri]?.isPlaying() == true }
        audioPlayer.setCurrentTime(1.0)
    }

    private fun beginInterruption() {
        audioPlayers.values.forEach { it.pause() }
        post(AVAudioSessionInterruptionTypeKey to AVAudioSessionInterruptionTypeBegan)
    }

    private fun endInterruption() = post(
        AVAudioSessionInterruptionTypeKey to AVAudioSessionInterruptionTypeEnded,
        AVAudioSessionInterruptionOptionKey to AVAudioSessionInterruptionOptionShouldResume,
    )

    private fun post(vararg userInfo: Pair<String?, ULong>) {
        NSNotificationCenter.defaultCenter.postNotificationName(
            aName = AVAudioSessionInterruptionNotification!!,
            `object` = null,
            userInfo = userInfo.associate { (key, value) -> key to NSNumber.numberWithUnsignedLong(value) },
        )
        passTime(milliseconds = 50)
    }

    @Test
    fun whatPlayedBeforeAnInterruptionPlaysAfterIt() {
        play()

        beginInterruption()
        assertFalse(audioPlayer.isPlaying())
        endInterruption()

        assertTrue(audioPlayer.isPlaying(), "The music stayed silent")
        assertTrue(musicManager.isPlaying(uri))
    }

    @Test
    fun whatTheGamePausesDuringAnInterruptionStaysPaused() {
        play()

        beginInterruption()
        musicManager.pause(uri)
        endInterruption()

        assertFalse(audioPlayer.isPlaying(), "The music came back though it was paused")
        assertFalse(musicManager.isPlaying(uri))
    }

    @Test
    fun whatTheGameStopsDuringAnInterruptionStaysStopped() {
        play()

        beginInterruption()
        musicManager.stop(uri)
        endInterruption()

        assertFalse(audioPlayer.isPlaying())
    }

    @Test
    fun whatWasPausedBeforeAnInterruptionStaysPaused() {
        play()
        musicManager.pause(uri)

        beginInterruption()
        endInterruption()

        assertFalse(audioPlayer.isPlaying())
    }

    @Test
    fun aTrackThatEndsAfterTheAppWasSuspendedNoLongerCountsAsPlaying() {
        play(shouldLoop = false)

        post(
            AVAudioSessionInterruptionTypeKey to AVAudioSessionInterruptionTypeBegan,
            AVAudioSessionInterruptionWasSuspendedKey to 1UL,
        )
        audioPlayer.reachEnd()

        assertFalse(musicManager.isPlaying(uri))
    }

    @Test
    fun aTrackThatHasPlayedToItsEndDoesNotStartAgain() {
        play(shouldLoop = false)
        audioPlayer.reachEnd()

        beginInterruption()
        endInterruption()

        assertFalse(audioPlayer.isPlaying())
    }
}
