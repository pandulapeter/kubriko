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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.NoInput
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.coroutines.CompletableDeferred

/**
 * An AI's change that holds the change lock until [gate], and leaves [definition].
 */
internal fun gatedChange(gate: CompletableDeferred<Unit>, definition: ActorTypeDefinition): Invocation<*> = Invocation(
    command = object : WriteCommand<NoInput> {
        override val name = "gated"
        override val description = "gated"
        override val inputSerializer = NoInput.serializer()

        override fun validate(context: CommandContext, input: NoInput): Rejection? = null

        override fun retainedBytes(input: NoInput): Long = 0

        @OptIn(EditorMutation::class)
        override suspend fun apply(context: CommandContext, input: NoInput): Applied {
            gate.await()
            context.blockTypes!!.put(definition)
            return Applied(inverse = null)
        }
    },
    input = NoInput,
)
