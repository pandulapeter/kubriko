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
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.DeletingCommand
import com.pandulapeter.kubrikoCreator.commands.LookupProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames
import com.pandulapeter.kubrikoCreator.commands.deleteWithUsages
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Deletes a routine from every type of its family: the Events with its steps go, and the Blocks starting and stopping it
 * name none, as when its Event is removed.
 */
@OptIn(EditorMutation::class)
public object DeleteRoutine : DeletingCommand<DeleteRoutine.Input> {
    override val name: String = "delete_routine"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun subject(input: Input): RelationSubject = RelationSubject.Routine(input.actorType, input.routine)

    override fun target(context: CommandContext, input: Input): CommandTarget = CommandTarget.BlockType(input.actorType)

    override fun validate(context: CommandContext, input: Input): Rejection? = context.validateType(input.actorType) ?: run {
        val routineNames = context.routineNamesOf(input.actorType)
        if (input.routine in routineNames) {
            null
        } else {
            SimilarNames.rejection(LookupProblem.ROUTINE_UNKNOWN, LookupProblem.ROUTINE_UNKNOWN_SIMILAR, input.routine, routineNames, input.actorType, input.routine)
        }
    }

    override fun followed(input: Input, type: FollowedType): Input? = input.copy(actorType = type.now.name)

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied = context.unchoosingGoneRoutines { context.deleteWithUsages(subject(input), delete = null) }

    @Serializable
    public data class Input(
        @SerialName("actorType") val actorType: String,
        @SerialName("routine") val routine: String,
    )
}
