/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockKind
import com.pandulapeter.kubrikoCreator.actors.BlockNesting
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.CustomBlockNaming
import com.pandulapeter.kubrikoCreator.actors.CustomBlockSentence
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NoteBlock
import com.pandulapeter.kubrikoCreator.actors.isAvailableIn
import com.pandulapeter.kubrikoCreator.actors.takesTime
import com.pandulapeter.kubrikoCreator.actors.waitProblem

/**
 * What a line written on a type's page can become.
 */
internal sealed interface WrittenLineOffer {

    /**
     * The Block it is the sentence of.
     */
    data class Sentence(val block: BlockDefinition) : WrittenLineOffer

    /**
     * A call of a new custom Block reading as [sentence], whose own Blocks are still to be made.
     */
    data class CustomBlock(val sentence: String) : WrittenLineOffer {
        val event = EventDefinition(EventType.CUSTOM_BLOCK, name = CustomBlockNaming.nameFor(sentence), sentence = sentence)
        val call = BlockDefinition.CallBlock(event.name.orEmpty())
    }

    /**
     * A note, which the assistant is asked to put Blocks in the place of if it [asksAssistant].
     */
    data class Note(val text: String, val asksAssistant: Boolean) : WrittenLineOffer {
        val block = NoteBlock(text)
    }
}

/**
 * What [line] can become where the Blocks of [event] have the scope [scope]: the Blocks [sentences]
 * finds first, then what keeps a line that is none of them.
 *
 * @param isInSection Whether there is a section to end.
 */
internal fun writtenLineOffers(
    line: String,
    event: EventDefinition,
    scope: BlockScope,
    sentences: TypedSentences,
    isInSection: Boolean,
    isAssistantReady: Boolean,
): List<WrittenLineOffer> {
    val text = line.trim()
    if (text.isEmpty()) return emptyList()
    val blocks = sentences.matching(line).asSequence()
        .filter { scope.takes(it, event) && (it != BlockDefinition.End || isInSection) }
        .take(MAXIMUM_SENTENCES)
        .map(WrittenLineOffer::Sentence)
    val note = WrittenLineOffer.Note(text, asksAssistant = false)
    val custom = text.takeIf { it.length <= CustomBlockSentence.MAXIMUM_LENGTH && '{' !in it }?.let(WrittenLineOffer::CustomBlock)
    return blocks.toList() + listOfNotNull(note, custom, note.copy(asksAssistant = true).takeIf { isAssistantReady })
}

/**
 * Whether [block] can be among the Blocks of [event] where they have this scope.
 */
internal fun BlockScope.takes(block: BlockDefinition, event: EventDefinition): Boolean {
    val hasOther = otherActor != null
    val canWait = waitProblem == null
    return BlockKind.of(block).isOfferedIn(event.type, kind, event.result, hasOther, canWait) && block.isAvailableIn(event.type, kind, hasOther) && (canWait || !block.takesTime(this))
}

/**
 * How many sections the Block before [gap] of these is in, or opens: how deep a Block put there is.
 */
internal fun List<BlockDefinition>.depthAt(gap: Int): Int = BlockNesting.of(take(gap)).second

private const val MAXIMUM_SENTENCES = 6
