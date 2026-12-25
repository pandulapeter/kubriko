/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.sentences

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.ConversationCheck
import com.pandulapeter.kubrikoCreator.actors.ConversationPartner
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.Speaker

/**
 * Reads the Blocks and conditions about conversations, for [BlockForms] and [ConditionForms]: what one is made of only in one, and
 * the others only in a project that has any, so that no other is offered them.
 */
internal class ConversationForms(private val scope: BlockScope, private val values: ValueForms) {
    private val name = NameRule(scope.conversations.keys.map { it to it } + (UNCHOSEN to "")) or scope.conversations.keys.singleOrNull().orEmpty()
    private val text = values.quoted or ""

    /**
     * A text in quotes, or the rest of a line that isn't being typed, whatever it says, since a script has what is said in no quotes.
     */
    private val said = restOf(SentenceLine::wholeText) or ""

    /**
     * The same as a name, which the period ending the line is no part of.
     */
    private val sectionName = restOf(SentenceLine::text) or ""

    /**
     * A text in quotes, or the rest of what [textOf] gives of a line that isn't being typed. Quotes that aren't closed, as those of
     * what goes on in the next line aren't, hold all of it.
     */
    private fun restOf(textOf: (SentenceLine) -> String): SentenceRule<String> {
        val rest = SentenceRule<String> { line, at ->
            val first = line.tokens.getOrNull(at)
            when {
                line.isTyped || first == null || first.text == ":" -> emptyList()
                first.isUnclosedQuote -> listOf(Reading(QuotedText.unescape(textOf(line).substring(first.start + 1)), line.tokens.size))
                first.kind == SentenceToken.Kind.QUOTED && line.isAtEnd(at + 1) -> emptyList()
                else -> listOf(Reading(textOf(line).substring(first.start), line.tokens.size, UNQUOTED_COST))
            }
        }
        val quoted = SentenceRule<String> { line, at -> if (!line.isTyped && line.tokens.getOrNull(at)?.isUnclosedQuote == true) emptyList() else line.read(values.quoted, at) }
        return anyOf(quoted, rest)
    }

    val blocks: SentenceRule<BlockDefinition> = anyOf(if (scope.typeName == Conversations.TYPE_NAME) anyOf(parts()) else anyOf(), if (scope.conversations.isEmpty()) anyOf() else anyOf(others()), if (scope.kind == BlockTypeKind.ACTOR) sayingAloud() else anyOf())

    private fun parts(): List<SentenceRule<BlockDefinition>> {
        val speaker = anyOf(
            form(BlockPhrase.NARRATOR) { Speaker.Narrator },
            form(BlockPhrase.PLAYER) { Speaker.Player },
            form(BlockPhrase.OTHER_SPEAKER) { Speaker.Other },
            values.castNameOrNone.map { Speaker.Member(it) },
            NameRule(ScriptSpeakers.namesIn(scope)).costing(SCRIPT_COST),
        ) or Speaker.Narrator
        return listOf(
            form(BlockPhrase.SAY, speaker, said) { who, line -> ConversationBlock.Say(who, line) },
            form(BlockPhrase.SAY_FOR, speaker, text, values.seconds or NumberValue.Fixed(2f)) { who, said, seconds -> ConversationBlock.Say(who, said, seconds) },
            form(BlockPhrase.CHOICE, text) { ConversationBlock.Choice(it) },
            form("Choice: %1\$s", said) { ConversationBlock.Choice(it) }.costing(SCRIPT_COST),
            form("> %1\$s", said) { ConversationBlock.Choice(it) }.costing(SCRIPT_COST),
            form(BlockPhrase.SECTION, text) { ConversationBlock.Section(it) },
            form("Section: %1\$s", sectionName) { ConversationBlock.Section(it) }.costing(SCRIPT_COST),
            form(BlockPhrase.GO_TO_SECTION, sectionName) { ConversationBlock.GoToSection(it) },
        )
    }

    private fun sayingAloud(): SentenceRule<BlockDefinition> = form(BlockPhrase.SAY_ALOUD, text, values.seconds or NumberValue.Fixed(2f)) { said, seconds -> ConversationBlock.SayAloud(said, seconds) }

    private fun others(): List<SentenceRule<BlockDefinition>> = listOf(
        form(BlockPhrase.START_CONVERSATION, name) { ConversationBlock.StartConversation(it) },
        if (scope.kind == BlockTypeKind.ACTOR) form(BlockPhrase.START_CONVERSATION_WITH_THIS, name) { ConversationBlock.StartConversation(it, ConversationPartner.THIS) } else anyOf(),
        values.aboutOther(form(BlockPhrase.START_CONVERSATION_WITH_OTHER, name) { ConversationBlock.StartConversation(it, ConversationPartner.OTHER) }),
        form(BlockPhrase.END_CONVERSATION) { ConversationBlock.EndConversation },
        form(BlockPhrase.ADVANCE_CONVERSATION) { ConversationBlock.AdvanceConversation },
        form(BlockPhrase.HIGHLIGHT_CHOICE, values.number or NumberValue.Fixed(1f)) { ConversationBlock.HighlightChoice(it) },
    )

    val conditions: SentenceRule<ConditionDefinition> = if (scope.conversations.isEmpty()) {
        anyOf()
    } else {
        anyOf(
            form(ConditionPhrase.CONVERSATION_HELD) { ConditionDefinition.Conversation() },
            form(ConditionPhrase.NO_CONVERSATION_HELD) { ConditionDefinition.Conversation(isSo = false) },
            form(ConditionPhrase.THIS_CONVERSATION_HELD, name) { ConditionDefinition.Conversation(conversation = it) },
            form(ConditionPhrase.THIS_CONVERSATION_NOT_HELD, name) { ConditionDefinition.Conversation(conversation = it, isSo = false) },
            form(ConditionPhrase.CONVERSATION_INTERRUPTED) { ConditionDefinition.Conversation(ConversationCheck.INTERRUPTED) },
            form(ConditionPhrase.CONVERSATION_NOT_INTERRUPTED) { ConditionDefinition.Conversation(ConversationCheck.INTERRUPTED, isSo = false) },
        )
    }

    private companion object {
        const val SCRIPT_COST = 1
        const val UNQUOTED_COST = 3
    }
}
