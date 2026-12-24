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
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import com.pandulapeter.kubrikoCreator.template.TemplateUpgrade
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Has every game played on the desktop show its Actors' states above them while it is asked to, one that plays already too.
 *
 * @param projectUpgrade What the project's template files need: older ones don't tell the states.
 */
internal class ShownStates(
    private val sessions: SessionController,
    private val console: ConsoleLog,
    private val projectUpgrade: () -> TemplateUpgrade,
    scope: CoroutineScope,
) {
    private val isShown = MutableStateFlow(false)

    /**
     * Whether the game that plays shows them, as far as it was told.
     */
    private var isGameShowing = false

    init {
        scope.launch {
            val isPlaying = sessions.state.map { it == SessionState.Running(SessionMode.PLAY) }.distinctUntilChanged()
            combine(isPlaying, isShown, ::Pair).collectLatest { (isPlaying, isShown) ->
                if (!isPlaying) {
                    isGameShowing = false
                } else if (isShown != isGameShowing) {
                    isGameShowing = isShown
                    tell(isShown)
                }
            }
        }
    }

    /**
     * Shows the states from now on, or no longer if not [isShown].
     */
    fun show(isShown: Boolean) {
        this.isShown.value = isShown
    }

    private suspend fun tell(isShown: Boolean) {
        val answer = sessions.request(ANSWER_TIMEOUT, GameRequests.SHOW_STATES_PROTOCOL_VERSION) { id -> SessionCommand.ShowStates(id, isShown) }
        val isRefused = answer == GameAnswer.Unsupported || (answer as? GameAnswer.Answered)?.message is SessionMessage.CommandFailed
        if (isShown && (isRefused || projectUpgrade() is TemplateUpgrade.Needed)) {
            console.append(ConsoleEntry.Status(WorkspaceStatus.STATES_NEED_UPGRADE))
        }
    }

    private companion object {
        const val ANSWER_TIMEOUT = 10_000L
    }
}
