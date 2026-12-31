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
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSNumber
import platform.Foundation.numberWithUnsignedLong
import kotlin.concurrent.Volatile
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Posts the notifications of the system, which pauses the players itself as an interruption begins. */
class AudioInterruptionTest {
    @Volatile
    private var isAudioTaken = false
    private val audioPlayers = mutableMapOf<String, FakeAudioPlayer>()
    private val musicManager = MusicManagerImpl(
        isLoggingEnabled = false,
        instanceNameForLogging = null,
        initialMusicPlayer = InterruptibleMusicPlayer { uri -> FakeAudioPlayer(uri, canPlay = { !isAudioTaken }).also { audioPlayers[uri] = it } },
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
        isAudioTaken = true
        audioPlayers.values.forEach { it.pause() }
        post(AVAudioSessionInterruptionTypeKey to AVAudioSessionInterruptionTypeBegan)
    }

    private fun endInterruption() {
        isAudioTaken = false
        post(
            AVAudioSessionInterruptionTypeKey to AVAudioSessionInterruptionTypeEnded,
            AVAudioSessionInterruptionOptionKey to AVAudioSessionInterruptionOptionShouldResume,
        )
    }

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
    fun musicStartedDuringAnInterruptionPlaysAfterIt() {
        musicManager.preload(uri)
        awaitUntil("The music never loaded") { uri in audioPlayers }
        beginInterruption()

        musicManager.play(uri)
        passTime(milliseconds = 100)
        assertFalse(musicManager.isPlaying(uri))
        endInterruption()

        assertTrue(audioPlayer.isPlaying(), "The music stayed silent")
    }

    @Test
    fun theGameCanBringItsMusicBackAfterAnInterruptionWhoseEndIsNeverTold() {
        play()
        beginInterruption()
        isAudioTaken = false

        musicManager.play(uri)

        awaitUntil("The music never came back") { audioPlayer.isPlaying() }
    }

    /** That the app was suspended is told as the beginning of an interruption that never ends, once it is back. */
    @Test
    fun aTrackThatEndedAfterTheAppWasSuspendedDoesNotComeBackWithTheNextInterruption() {
        play(shouldLoop = false)
        post(AVAudioSessionInterruptionTypeKey to AVAudioSessionInterruptionTypeBegan)
        audioPlayer.reachEnd()
        assertFalse(musicManager.isPlaying(uri))

        beginInterruption()
        endInterruption()

        assertFalse(audioPlayer.isPlaying())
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
