/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.FollowedType
import com.pandulapeter.kubrikoCreator.actors.RuleList
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.keepingTypes
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Moves a rule of an Actor type, with the sections holding only it, before or after another rule, staying in the sections
 * it shares with them ([RuleList.moved]), which changes the order its rules are read in.
 */
@OptIn(EditorMutation::class)
public object MoveRule : WriteCommand<MoveRule.Input> {
    override val name: String = "move_rule"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.BlockType(input.actorType, input.targetEventIndex)

    override fun validate(context: CommandContext, input: Input): Rejection? = validateStructure(context, input) ?: when (val move = moved(context, input)) {
        is RuleList.Move.Refused -> Rejection(move.problem.toCommandProblem())
        is RuleList.Move.Moved -> if (input.targetEventIndex == input.eventIndex) {
            null
        } else {
            validateBlocks(move.definition.events[input.targetEventIndex], move.movedTo, context.scopeOf(move.definition))
        }
    }

    override fun validateRestoring(context: CommandContext, input: Input): Rejection? = validateStructure(context, input)

    private fun validateStructure(context: CommandContext, input: Input) = context.validateActorType(input.actorType)
        ?: context.validateBlock(input.actorType, input.eventIndex, input.blockIndex)
        ?: context.validateEvent(input.actorType, input.targetEventIndex)
        ?: input.targetBlockIndex?.let { context.validateBlock(input.actorType, input.targetEventIndex, it) }

    override fun followed(input: Input, type: FollowedType): Input? {
        val rule = type.block(input.eventIndex, input.blockIndex) ?: return null
        val moved = input.copy(actorType = type.now.name, eventIndex = rule.eventIndex, blockIndex = rule.blockIndex)
        return if (input.targetBlockIndex == null) {
            type.event(input.targetEventIndex)?.let { moved.copy(targetEventIndex = it) }
        } else {
            type.block(input.targetEventIndex, input.targetBlockIndex)?.let { moved.copy(targetEventIndex = it.eventIndex, targetBlockIndex = it.blockIndex) }
        }
    }

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.keepingTypes {
        val move = moved(context, input)
        check(move is RuleList.Move.Moved) { "A rule moved where it can't go." }
        context.requireBlockTypes.put(move.definition)
    }

    private fun moved(context: CommandContext, input: Input) = RuleList.moved(
        definition = context.requireActorType(input.actorType),
        family = context.model.family,
        eventIndex = input.eventIndex,
        blockIndex = input.blockIndex,
        targetEventIndex = input.targetEventIndex,
        targetBlockIndex = input.targetBlockIndex,
        isAfter = input.isAfter,
    )

    private fun RuleList.MoveProblem.toCommandProblem() = when (this) {
        RuleList.MoveProblem.NOT_A_RULE, RuleList.MoveProblem.TARGET_NOT_A_RULE -> CommandProblem.RULE_UNKNOWN
        RuleList.MoveProblem.TARGET_NOT_DECIDING -> CommandProblem.RULE_TARGET_NOT_DECIDING
        RuleList.MoveProblem.OTHER_SECTIONS -> CommandProblem.RULE_OTHER_SECTIONS
        RuleList.MoveProblem.UNENDED_NOT_LAST -> CommandProblem.RULE_SECTION_UNENDED_NOT_LAST
        RuleList.MoveProblem.ALREADY_THERE -> CommandProblem.RULE_ALREADY_THERE
        RuleList.MoveProblem.OTHER_GROUP -> CommandProblem.RULE_OTHER_GROUP
    }

    /**
     * @param blockIndex The rule's Switch to Block, or the Run the parent's Event Block standing for the parent's rules.
     * @param targetBlockIndex The rule it goes before or ([isAfter]) after, or null for the end of the Event at
     *   [targetEventIndex], where only a rule outside every section goes.
     */
    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("eventIndex") val eventIndex: Int,
        @SerialName("blockIndex") val blockIndex: Int,
        @SerialName("targetEventIndex") val targetEventIndex: Int,
        @SerialName("targetBlockIndex") val targetBlockIndex: Int? = null,
        @SerialName("isAfter") val isAfter: Boolean = false,
    )
}
