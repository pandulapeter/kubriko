/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.project

import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.template.GameTarget
import com.pandulapeter.kubrikoCreator.template.TargetChange
import com.pandulapeter.kubrikoCreator.template.TargetProblem
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import java.io.IOException

/**
 * Turns one of the game's targets on or off in its build files. When turning it back brings every file it changes back
 * as it was (`TargetChange.Proposed.isReversible`; the files it creates stay), that is its undo step; otherwise it can't be
 * undone, and clears the history, as the change it showed said.
 */
@OptIn(EditorMutation::class)
public object SetTarget : WriteCommand<SetTarget.Input> {
    override val name: String = "set_target"
    override val inputSerializer: KSerializer<Input> = Input.serializer()
    override val isDestructive: Boolean = true

    override fun target(context: CommandContext, input: Input): CommandTarget? = CommandTarget.Project

    override fun validate(context: CommandContext, input: Input): Rejection? = context.targetsOrRejection(input.target).second

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val targets = context.targetsOrRejection(input.target).first ?: return Applied.failed(checkNotNull(validate(context, input)))
        val outcome = withContext(context.ioDispatcher) {
            try {
                when (val change = targets.change(input.target, input.isOn)) {
                    is TargetChange.Refused -> Applied.failed(Rejection(change.problem, change.arguments))
                    is TargetChange.Proposed -> when {
                        input.changeId != null && input.changeId != change.id -> Applied.failed(Rejection(TargetProblem.CHANGED_SINCE_SHOWN, input.target.key))
                        !context.editing(change.changes.map { it.path }) { targets.apply(change) } -> Applied.failed(Rejection(TargetProblem.CHANGED_WHILE_APPLYING, input.target.key))
                        else -> change
                    }
                }
            } catch (exception: IOException) {
                Applied.failed(exception)
            }
        }
        if (outcome is Applied) return outcome
        context.buildFiles.onUpgraded()
        return if ((outcome as TargetChange.Proposed).isReversible) {
            Applied(inverse = Invocation(SetTarget, Input(input.target, !input.isOn)))
        } else {
            Applied(inverse = null, isRewritingFiles = true)
        }
    }

    @Serializable
    public data class Input(
        @SerialName("target") val target: GameTarget,
        @SerialName("isOn") val isOn: Boolean,
        @SerialName("changeId") val changeId: String? = null,
    )
}
