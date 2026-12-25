/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.BlockTypeKind
import com.pandulapeter.kubrikoCreator.actors.BlockTypeNaming
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.ConversationCheck
import com.pandulapeter.kubrikoCreator.actors.ConversationPartner
import com.pandulapeter.kubrikoCreator.actors.GeneratedNames
import com.pandulapeter.kubrikoCreator.actors.Speaker
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.stringLiteral
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.templateLiteral
import com.pandulapeter.kubrikoCreator.actors.codegen.BlockCodeGenerator.withValuesOf

/**
 * What the conversation Blocks and condition become ([ConversationsCode]). Those a conversation is made of are steps of its
 * routine, which [RoutineCode] writes from the parts here.
 */
internal object ConversationBlockCode {

    /**
     * The code of [block] where nothing waits for it: starting a conversation only starts it there.
     */
    fun of(block: ConversationBlock, scope: BlockScope): BlockCode {
        if (block is ConversationBlock.StartConversation) return startingOf(block, scope)?.let { it.copy(lines = listOf(it.lines.single())) } ?: missingCommentOf(block)
        if (block is ConversationBlock.SayAloud) return sayingAloudOf(block, scope)
        when (block) {
            is ConversationBlock.Section -> return BlockCode(listOf(if (block.name.isEmpty()) "// Give this section a name to go to it by." else "// Nothing goes to this section: another before it is called ${block.name}, or it is inside another Block."))
            is ConversationBlock.GoToSection -> return BlockCode(listOf(if (block.name.isEmpty()) "// Choose the section this Block goes to." else "// This conversation has no section called ${block.name} to go to."))
            else -> Unit
        }
        if (scope.conversations.isEmpty()) return BlockCode(listOf("// The game has no conversation yet for this Block."))
        val receiver = ConversationsCode.receiverIn(scope)
        val line = when (block) {
            ConversationBlock.EndConversation -> "${receiver}end()"
            ConversationBlock.AdvanceConversation -> "${receiver}advance()"
            is ConversationBlock.HighlightChoice -> "${receiver}highlight(${NumberValueCode.whole(block.by, scope)})"
            is ConversationBlock.Say, is ConversationBlock.Choice, is ConversationBlock.Section, is ConversationBlock.GoToSection, is ConversationBlock.StartConversation, is ConversationBlock.SayAloud,
            -> error("A conversation generates ${block::class.simpleName} itself (RoutineCode).")
        }
        return BlockCode(listOf(line), needs = ConversationsCode.needIn(scope))
    }

    private fun sayingAloudOf(block: ConversationBlock.SayAloud, scope: BlockScope): BlockCode {
        val line = lineOf(block.text, speaker = null, scope)
        return line.copy(lines = listOf("${ConversationsCode.receiverIn(scope)}sayAloud(this, ${line.lines.single()}, ${NumberValueCode.float(block.seconds, scope)})"), needs = line.needs + ConversationsCode.needIn(scope))
            .withValuesOf(block, scope)
    }

    /**
     * The call starting [block]'s conversation, an expression of its number, or null if there is no such conversation, or no
     * Actor like the one it is to be held with.
     */
    fun startingOf(block: ConversationBlock.StartConversation, scope: BlockScope): BlockCode? =
        argumentsOf(block, scope)?.let { BlockCode(listOf("${ConversationsCode.receiverIn(scope)}start($it)"), needs = ConversationsCode.needIn(scope)) }

    /**
     * The call having the conversation [block] starts follow the one it is in, or null as for [startingOf].
     */
    fun followingOf(block: ConversationBlock.StartConversation, scope: BlockScope): String? = argumentsOf(block, scope)?.let { "_goOnWith($it)" }

    fun missingCommentOf(block: ConversationBlock.StartConversation) = BlockCode(
        listOf(if (block.conversation.isEmpty()) "// Choose a conversation for this Block." else "// This Block starts no conversation: there is none called so, or nobody to hold it with."),
    )

    private fun argumentsOf(block: ConversationBlock.StartConversation, scope: BlockScope): String? {
        if (block.conversation !in scope.conversations) return null
        val partner = when (block.with) {
            ConversationPartner.NONE -> null
            ConversationPartner.THIS -> if (scope.kind == BlockTypeKind.ACTOR) "this" else return null
            ConversationPartner.OTHER -> if (scope.otherActor != null) OtherActorCode.OTHER else return null
        }
        return listOfNotNull(stringLiteral(block.conversation), partner).joinToString()
    }

    /**
     * [condition] as an expression: false about a conversation that doesn't exist, whatever is asked.
     */
    fun condition(condition: ConditionDefinition.Conversation, scope: BlockScope): BlockCode {
        val name = condition.conversation?.takeIf { condition.check == ConversationCheck.HELD }
        if (name != null && name !in scope.conversations) return BlockCode(listOf("false"))
        if (scope.conversations.isEmpty()) return BlockCode(listOf((!condition.isSo).toString()))
        val receiver = ConversationsCode.receiverIn(scope)
        val check = when (condition.check) {
            ConversationCheck.HELD -> if (name == null) "${receiver}isPlaying" else "${receiver}isHeld(${stringLiteral(name)})"
            ConversationCheck.INTERRUPTED -> "${receiver}wasInterrupted"
        }
        return BlockCode(listOf((if (condition.isSo) "" else "!") + check), needs = ConversationsCode.needIn(scope))
    }

    /**
     * Saying the line of [block], which is before the choices of a question if it [isBeforeChoices].
     */
    fun sayingOf(block: ConversationBlock.Say, scope: BlockScope, isBeforeChoices: Boolean): BlockCode {
        val speaker = when (val speaker = block.speaker) {
            Speaker.Narrator -> null
            Speaker.Player -> ConversationsCode.speakerCode(ConversationTexts.PLAYER)
            Speaker.Other -> BlockTypeNaming.wordsOf(scope.otherActor?.actorType.orEmpty()).let { name -> "_other(${listOfNotNull(name, ConversationTexts.keyOf(name)).joinToString(transform = ::stringLiteral)})" }
            is Speaker.Member -> if (speaker.name in scope.cast) "speakerOf(${stringLiteral(speaker.name)})" else null
        }
        val line = lineOf(block.text, speaker, scope)
        val arguments = listOfNotNull(
            line.lines.single(),
            block.seconds?.let { "seconds = ${NumberValueCode.float(it, scope)}" },
            "isBeforeChoices = true".takeIf { isBeforeChoices },
        )
        return line.copy(lines = listOf("_say(${arguments.joinToString()})")).withValuesOf(block, scope)
    }

    /**
     * Adding [block] to what is offered next, under [number].
     */
    fun offeringOf(block: ConversationBlock.Choice, number: Int, scope: BlockScope): BlockCode =
        lineOf(block.text, speaker = null, scope).let { it.copy(lines = listOf("_addChoice($number, ${it.lines.single()})")) }

    /**
     * [text] as a line [speaker] (an expression) says, in the player's language where the game is translated to it.
     */
    fun lineOf(text: String, speaker: String?, scope: BlockScope): BlockCode = templateLiteral(text, scope).let { template ->
        val resourceArguments = ConversationTexts.keyOf(text, template)?.let { key ->
            listOfNotNull("key = ${stringLiteral(key)}", template.values.takeIf { it.isNotEmpty() }?.joinToString(prefix = "values = kotlin.collections.listOf<Any>(", postfix = ")"))
        }.orEmpty()
        BlockCode(
            lines = listOf("${GeneratedNames.LINE}(${(listOfNotNull(template.code, speaker) + resourceArguments).joinToString()})"),
            needs = if (template.usesNumberText) setOf(BlockNeed.NUMBER_TEXT) else emptySet(),
            managers = template.managers,
        )
    }
}
