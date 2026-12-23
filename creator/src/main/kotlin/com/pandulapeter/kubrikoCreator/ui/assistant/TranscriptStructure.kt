/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.assistant

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.pandulapeter.kubrikoCreator.ai.assistant.TranscriptItem

/**
 * What a transcript's item is, which with its place among the items alike names it in the list.
 */
internal enum class TranscriptItemKind {
    USER_MESSAGE,
    AGENT_MESSAGE,
    THOUGHT,
    TOOL_CALL,
    TURN_CHANGES,
    TURN_REVIEW,
    TURN_ENDED,
    FAILURE,
    ;

    companion object {
        fun of(item: TranscriptItem) = when (item) {
            is TranscriptItem.UserMessage -> USER_MESSAGE
            is TranscriptItem.AgentMessage -> AGENT_MESSAGE
            is TranscriptItem.Thought -> THOUGHT
            is TranscriptItem.ToolCall -> TOOL_CALL
            is TranscriptItem.TurnChanges -> TURN_CHANGES
            is TranscriptItem.TurnReview -> TURN_REVIEW
            is TranscriptItem.TurnEnded -> TURN_ENDED
            is TranscriptItem.Failure -> FAILURE
        }
    }
}

/**
 * An item's key in the transcript's list: the [ordinal]th item of its [kind], which stays what it is while the item's
 * text streams in, and when a turn's changes are slipped in before its final answer.
 */
internal data class TranscriptKey(
    val kind: TranscriptItemKind,
    val ordinal: Int,
)

/**
 * The key of each of [items], in their order: [previous] itself while it still names them all, and its keys for the
 * items it still names otherwise, so a message streaming in allocates nothing here.
 */
internal fun transcriptKeysOf(items: List<TranscriptItem>, previous: List<TranscriptKey> = emptyList()): List<TranscriptKey> {
    val counts = IntArray(TranscriptItemKind.entries.size)
    var isPreviousKept = previous.size == items.size
    val keys = ArrayList<TranscriptKey>(if (isPreviousKept) 0 else items.size)
    items.forEachIndexed { index, item ->
        val kind = TranscriptItemKind.of(item)
        val ordinal = counts[kind.ordinal]++
        val known = previous.getOrNull(index)?.takeIf { it.kind == kind && it.ordinal == ordinal }
        if (isPreviousKept && known == null) {
            isPreviousKept = false
            keys.addAll(previous.subList(0, index))
        }
        if (!isPreviousKept) keys += known ?: TranscriptKey(kind, ordinal)
    }
    return if (isPreviousKept) previous else keys
}

/**
 * The tool calls among [items], in their order, which is all a conversation's steps and questions are placed by:
 * [previous] itself while the calls are the same, so nothing is placed again for every chunk of a message.
 */
internal fun toolCallsOf(items: List<TranscriptItem>, previous: List<TranscriptItem.ToolCall> = emptyList()): List<TranscriptItem.ToolCall> {
    var count = 0
    val isPreviousKept = items.all { it !is TranscriptItem.ToolCall || previous.getOrNull(count++) == it } && count == previous.size
    return if (isPreviousKept) previous else items.filterIsInstance<TranscriptItem.ToolCall>()
}

/**
 * What became of each turn's changes among [items], by the revision the turn began at, whether or not the list shows the
 * turns' Keep and Undo: [previous] itself while it still holds.
 */
internal fun turnReviewStatesOf(
    items: List<TranscriptItem>,
    previous: Map<Int, TranscriptItem.TurnReview.State> = emptyMap(),
): Map<Int, TranscriptItem.TurnReview.State> {
    var count = 0
    val isPreviousKept = items.all { it !is TranscriptItem.TurnReview || previous[it.sinceRevision].also { count++ } == it.state } && count == previous.size
    return if (isPreviousKept) previous else items.filterIsInstance<TranscriptItem.TurnReview>().associate { it.sinceRevision to it.state }
}

/**
 * [items] as the list shows them: without the turns' Keep and Undo unless [isTurnReviewShown], and [items] itself when
 * that leaves nothing out.
 */
internal fun shownItemsOf(items: List<TranscriptItem>, isTurnReviewShown: Boolean) =
    if (isTurnReviewShown || items.none { it is TranscriptItem.TurnReview }) items else items.filterNot { it is TranscriptItem.TurnReview }

/**
 * What [derive] makes of [items], which gets its previous result to hand back while it still holds.
 */
@Composable
internal fun <T> rememberReusing(items: List<TranscriptItem>, initial: T, derive: (items: List<TranscriptItem>, previous: T) -> T): T {
    val previous = remember { arrayOfNulls<Any>(1).also { it[0] = initial } }
    @Suppress("UNCHECKED_CAST")
    return remember(items) { derive(items, previous[0] as T).also { previous[0] = it } }
}
