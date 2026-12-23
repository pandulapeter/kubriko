/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ai.assistant

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/**
 * Keeping or undoing what a conversation's turns changed, as its [transcript] offers.
 *
 * @param scope The conversation's.
 * @param toolsId The ID of the address at which the conversation reaches Kubriko Creator's tools.
 */
internal class TurnReviews(
    private val scope: CoroutineScope,
    private val project: OpenProjectAccess,
    private val transcript: MutableStateFlow<AssistantTranscript>,
    private val toolsId: StateFlow<String?>,
) {
    private val turnsBeingUndone = HashSet<Int>()

    /**
     * Keeps what the turn that began at [sinceRevision] changed.
     */
    fun keep(sinceRevision: Int) {
        if (!isOffered(sinceRevision)) return
        transcript.update { it.withTurnReviewState(sinceRevision, TranscriptItem.TurnReview.State.KEPT) }
        toolsId.value?.let { project.keepTurn(it, sinceRevision) }
    }

    /**
     * Reverts what the turn that began at [sinceRevision] changed, once, while it is offered.
     */
    fun undo(sinceRevision: Int) {
        val toolsId = toolsId.value ?: return
        if (!isOffered(sinceRevision)) return
        turnsBeingUndone += sinceRevision
        scope.launch {
            try {
                val remaining = project.undoTurn(toolsId, sinceRevision)
                val state = when (remaining) {
                    null -> TranscriptItem.TurnReview.State.NOT_UNDONE
                    0 -> TranscriptItem.TurnReview.State.UNDONE
                    else -> TranscriptItem.TurnReview.State.PARTLY_UNDONE
                }
                transcript.update { it.withTurnReviewState(sinceRevision, state) }
            } finally {
                turnsBeingUndone -= sinceRevision
            }
        }
    }

    private fun isOffered(sinceRevision: Int) = sinceRevision !in turnsBeingUndone &&
        transcript.value.items.any { it is TranscriptItem.TurnReview && it.sinceRevision == sinceRevision && it.state == TranscriptItem.TurnReview.State.OFFERED }
}
