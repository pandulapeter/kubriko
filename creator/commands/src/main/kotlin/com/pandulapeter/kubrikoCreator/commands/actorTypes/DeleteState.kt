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

import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.CompositeCommand
import com.pandulapeter.kubrikoCreator.commands.DeletingCommand
import com.pandulapeter.kubrikoCreator.commands.Descriptions
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames
import com.pandulapeter.kubrikoCreator.commands.deleteWithUsages
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

@OptIn(EditorMutation::class)
public object DeleteState : DeletingCommand<DeleteState.Input> {
    override val name: String = "delete_state"
    override val description: String = "Deletes a state of an Actor type with what names it in its family (its Events, Switch to Blocks, and checks), and the checks of it on the other Actor in every type."
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun subject(input: Input): RelationSubject = RelationSubject.State(input.actorType, input.state)

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.BlockType(input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateActorType(input.actorType) ?: run {
        val states = context.familyStatesOf(input.actorType)
        if (input.state in states) {
            validateCarryingFirstStates(context.actorTypesWith(removalsOf(context, input).map { RemoveState.removed(context, it) }), input.actorType)
        } else {
            SimilarNames.rejection(LookupProblem.STATE_UNKNOWN, LookupProblem.STATE_UNKNOWN_SIMILAR, input.state, states, input.actorType, input.state)
        }
    }

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val removals = removalsOf(context, input).map { Invocation(RemoveState, it) }
        return context.deleteWithUsages(subject(input), delete = removals.singleOrNull() ?: Invocation(CompositeCommand, CompositeCommand.Input(removals)))
    }

    private fun removalsOf(context: CommandContext, input: Input) = context.actorTypeFamily().let { family ->
        family.familyOf(family.rootOf(input.actorType)).filter { input.state in context.requireActorType(it).states }.map { RemoveState.Input(it, input.state) }
    }

    @Serializable
    public data class Input(
        @Description(Descriptions.TYPE_NAME)
        @SerialName("actorType") val actorType: String,
        @Description("The state's name.")
        @SerialName("state") val state: String,
    )
}
