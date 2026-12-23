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
 * @param isBusy Whether a turn of the conversation runs, whose agent may be changing the files an undo would put back.
 */
internal class TurnReviews(
    private val scope: CoroutineScope,
    private val project: OpenProjectAccess,
    private val transcript: MutableStateFlow<AssistantTranscript>,
    private val toolsId: StateFlow<String?>,
    private val isBusy: StateFlow<Boolean>,
) {
    private val turnsBeingUndone = HashSet<Int>()

    /**
     * Keeps what the turn that began at [sinceRevision] changed.
     */
    fun keep(sinceRevision: Int) {
        if (sinceRevision in turnsBeingUndone || stateOf(sinceRevision)?.isOffered != true) return
        transcript.update { it.withTurnReviewState(sinceRevision, TranscriptItem.TurnReview.State.KEPT) }
        toolsId.value?.let { project.keepTurn(it, sinceRevision) }
    }

    /**
     * Reverts what the turn that began at [sinceRevision] changed while no turn runs, if it is offered, or what is left of it
     * once part of it was reverted.
     */
    fun undo(sinceRevision: Int) {
        val toolsId = toolsId.value ?: return
        if (isBusy.value || sinceRevision in turnsBeingUndone || stateOf(sinceRevision)?.isUndoable != true) return
        turnsBeingUndone += sinceRevision
        scope.launch {
            try {
                val undone = project.undoTurn(toolsId, sinceRevision)
                val state = when {
                    undone == null -> TranscriptItem.TurnReview.State.NOT_UNDONE
                    undone.isWaitingForWrites -> TranscriptItem.TurnReview.State.WAITING_FOR_WRITES
                    undone.isRestUndoable -> TranscriptItem.TurnReview.State.PARTLY_UNDONE
                    undone.leftFileCount > 0 -> TranscriptItem.TurnReview.State.OTHERS_CHANGES_LEFT
                    else -> TranscriptItem.TurnReview.State.UNDONE
                }
                transcript.update { it.withTurnReviewState(sinceRevision, state) }
            } finally {
                turnsBeingUndone -= sinceRevision
            }
        }
    }

    private fun stateOf(sinceRevision: Int) = transcript.value.items.firstNotNullOfOrNull { item -> (item as? TranscriptItem.TurnReview)?.takeIf { it.sinceRevision == sinceRevision }?.state }

    private val TranscriptItem.TurnReview.State.isUndoable get() = isOffered || this == TranscriptItem.TurnReview.State.PARTLY_UNDONE
}
