/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.coroutines.CompletableDeferred

/**
 * An AI's change that holds the change lock until [gate], and leaves [definition], if there is one.
 */
public fun gatedChange(gate: CompletableDeferred<Unit>, definition: BlockTypeDefinition? = null): Invocation<*> = Invocation(
    command = object : WriteCommand<NoInput> {
        override val name = "gated"
        override val description = "gated"
        override val inputSerializer = NoInput.serializer()

        override fun validate(context: CommandContext, input: NoInput): Rejection? = null

        override fun retainedBytes(input: NoInput): Long = 0

        @OptIn(EditorMutation::class)
        override suspend fun apply(context: CommandContext, input: NoInput): Applied {
            gate.await()
            definition?.let { context.blockTypes!!.put(it) }
            return Applied(inverse = null)
        }
    },
    input = NoInput,
)
