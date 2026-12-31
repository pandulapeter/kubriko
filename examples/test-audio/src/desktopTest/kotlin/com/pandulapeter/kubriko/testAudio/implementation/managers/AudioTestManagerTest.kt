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

import com.pandulapeter.kubriko.Kubriko
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.manager.Manager
import com.pandulapeter.kubriko.manager.StateManager
import com.pandulapeter.kubriko.testFixtures.ManualKubriko
import com.pandulapeter.kubriko.testFixtures.RecordingMusicPlayer
import com.pandulapeter.kubriko.testFixtures.awaitCondition
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class AudioTestManagerTest {

    /** Tells which coroutines the instance runs: every playback starts in one of its own, in no order. */
    private class CoroutineObserver : Manager() {
        val jobs: Set<Job> get() = scope.coroutineContext.job.children.toSet()
    }

    /** Keeps every thread of the instance's coroutines busy from its start until [release], so that none of them has begun by then. */
    private class ThreadOccupier : Manager() {
        private val threadCount = Runtime.getRuntime().availableProcessors().coerceAtLeast(2)
        private val occupied = CountDownLatch(threadCount)
        val release = CountDownLatch(1)

        override fun onInitialize(kubriko: Kubriko) {
            repeat(threadCount) {
                scope.launch {
                    occupied.countDown()
                    release.await(5, TimeUnit.SECONDS)
                }
            }
            occupied.await(5, TimeUnit.SECONDS)
        }
    }

    private val musicPlayer = RecordingMusicPlayer()
    private val audioTestManager = AudioTestManager(webRootPathName = "")
    private val coroutineObserver = CoroutineObserver()
    private val track1Uri = audioTestManager.track1Uri
    private val track2Uri = audioTestManager.track2Uri
    private lateinit var kubriko: ManualKubriko

    private fun start(vararg earlierManagers: Manager) {
        kubriko = newManualKubriko(*earlierManagers, musicPlayer.musicManager, audioTestManager, coroutineObserver)
    }

    @AfterTest
    fun tearDown() = kubriko.dispose()

    private fun play(uri: String) = audioTestManager.togglePlayback(uri, isPlaying = false, shouldLoop = true)

    private fun awaitLoaded(uri: String) = awaitCondition {
        runBlocking { musicPlayer.musicManager.getLoadingProgress(uri).first() } == 1f
    }

    /** Waits until every playback asked for since [earlierJobs] has started or was called off. */
    private fun awaitPlaybacksSince(earlierJobs: Set<Job>) {
        val playbacks = coroutineObserver.jobs - earlierJobs
        awaitCondition { playbacks.all { it.isCompleted } }
    }

    /** Leaves the entry and selects it again while track 2 plays, whose playback is the last one to be asked for. */
    private fun hop() {
        audioTestManager.setMusicWanted(false)
        awaitCondition { musicPlayer.playingUris.isEmpty() }
        val earlierJobs = coroutineObserver.jobs
        audioTestManager.setMusicWanted(true)
        awaitCondition { track2Uri in musicPlayer.playingUris }
        awaitPlaybacksSince(earlierJobs)
    }

    private fun setFocused(isFocused: Boolean) {
        val stateManager = kubriko.kubriko.get<StateManager>()
        // Only a viewport sets it, through the engine's internals.
        stateManager.javaClass.getMethod("updateFocus", Boolean::class.javaPrimitiveType).invoke(stateManager, isFocused)
        awaitCondition { stateManager.isFocused.value == isFocused }
    }

    @Test
    fun onlyTheTrackThatPlayedContinuesOnceMusicIsWantedAgain() {
        start()
        play(track1Uri)
        play(track2Uri)
        awaitCondition { musicPlayer.playingUris == setOf(track1Uri, track2Uri) }
        audioTestManager.togglePlayback(track1Uri, isPlaying = true, shouldLoop = true)

        hop()

        assertEquals(setOf(track2Uri), musicPlayer.playingUris)
    }

    @Test
    fun aTrackIsSilencedEvenIfTheEntryIsLeftBeforeAnyCoroutineBegan() {
        val threadOccupier = ThreadOccupier()
        start(threadOccupier)
        val earlierJobs = coroutineObserver.jobs
        play(track1Uri)
        audioTestManager.setMusicWanted(false)
        threadOccupier.release.countDown()

        awaitPlaybacksSince(earlierJobs)
        awaitCondition { musicPlayer.playingUris.isEmpty() }
    }

    @Test
    fun aTrackThatIsStillLoadingWaitsUntilMusicIsWantedAgain() {
        musicPlayer.holdLoading(track1Uri)
        start()
        play(track2Uri)
        awaitCondition { track2Uri in musicPlayer.playingUris }
        val earlierJobs = coroutineObserver.jobs
        play(track1Uri)

        audioTestManager.setMusicWanted(false)
        awaitCondition { musicPlayer.playingUris.isEmpty() }
        musicPlayer.finishLoading(track1Uri)
        awaitPlaybacksSince(earlierJobs)
        assertEquals(emptySet(), musicPlayer.playingUris)

        audioTestManager.setMusicWanted(true)
        awaitCondition { musicPlayer.playingUris == setOf(track1Uri, track2Uri) }
    }

    @Test
    fun aTrackThatFailedToLoadIsNotPlayedLater() {
        musicPlayer.holdLoading(track1Uri)
        start()
        play(track2Uri)
        awaitCondition { track2Uri in musicPlayer.playingUris }
        val earlierJobs = coroutineObserver.jobs
        play(track1Uri)
        musicPlayer.failLoading(track1Uri)
        awaitLoaded(track1Uri)
        awaitPlaybacksSince(earlierJobs)
        musicPlayer.finishLoading(track1Uri)

        hop()

        assertEquals(setOf(track2Uri), musicPlayer.playingUris)
    }

    @Test
    fun aTrackThatLostTheFocusWhileLoadingIsNotPlayedLater() {
        musicPlayer.holdLoading(track1Uri)
        start()
        play(track2Uri)
        awaitCondition { track2Uri in musicPlayer.playingUris }
        val earlierJobs = coroutineObserver.jobs
        play(track1Uri)
        setFocused(false)
        awaitCondition { musicPlayer.playingUris.isEmpty() }
        musicPlayer.finishLoading(track1Uri)
        awaitLoaded(track1Uri)
        awaitPlaybacksSince(earlierJobs)
        setFocused(true)
        play(track2Uri)
        awaitCondition { track2Uri in musicPlayer.playingUris }

        hop()

        assertEquals(setOf(track2Uri), musicPlayer.playingUris)
    }
}
