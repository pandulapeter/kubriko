/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import com.pandulapeter.kubriko.creatorSession.protocol.SessionCommand
import com.pandulapeter.kubriko.creatorSession.protocol.SessionMessage
import com.pandulapeter.kubriko.creatorSession.protocol.SessionMode
import com.pandulapeter.kubrikoCreator.actors.StoryReading
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Where the story of the game played on the desktop is, asked of it again and again for as long as something collects
 * [reading].
 */
internal class FollowedStory(private val sessions: SessionController, scope: CoroutineScope) {
    private val _reading = MutableStateFlow<StoryReading?>(null)

    /**
     * What the game told last, or null while none plays and for one with no story to tell of.
     */
    val reading: StateFlow<StoryReading?> = _reading.asStateFlow()

    init {
        scope.launch {
            val isPlaying = sessions.state.map { it == SessionState.Running(SessionMode.PLAY) }.distinctUntilChanged()
            val isFollowed = _reading.subscriptionCount.map { it > 0 }.distinctUntilChanged()
            combine(isPlaying, isFollowed, ::Pair).collectLatest { (isPlaying, isFollowed) ->
                if (!isPlaying) _reading.value = null
                // A game that can't tell is asked again, less often, since another one may take its place without the state changing.
                while (isPlaying && isFollowed) delay(if (read()) INTERVAL else INTERVAL_WITHOUT_STORY)
            }
        }
    }

    /**
     * @return Whether there is a story.
     */
    private suspend fun read(): Boolean {
        val answer = try {
            request()
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: Exception) {
            // Asked again, as one that couldn't tell is.
            return false
        }
        // A game too busy to answer is still where it was.
        if (answer != GameAnswer.NoAnswer) _reading.value = ((answer as? GameAnswer.Answered)?.message as? SessionMessage.GameRead)?.values?.let(StoryReading::of)
        return _reading.value != null
    }

    private suspend fun request() = sessions.request(ANSWER_TIMEOUT, GameRequests.READ_GAME_PROTOCOL_VERSION, create = SessionCommand::ReadGame)

    private companion object {
        const val INTERVAL = 100L
        const val INTERVAL_WITHOUT_STORY = 1_000L
        const val ANSWER_TIMEOUT = 2_000L
    }
}
