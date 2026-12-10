/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.screenplay

import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.CommandTarget
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.NotATool
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.coroutines.withContext
import kotlinx.serialization.KSerializer

/**
 * Writes a page [RemovePage] deleted back byte for byte, whatever its name, length, and encoding, which the user may
 * have given it outside Kubriko Creator, and never over a page made since.
 */
@OptIn(EditorMutation::class)
internal object RestorePage : WriteCommand<RestorePage.Input> {
    override val name = "restore_page"
    override val description = ""
    override val inputSerializer: KSerializer<Input> = NotATool("RestorePage")

    override fun target(context: CommandContext, input: Input) = CommandTarget.Page(input.page)

    override fun retainedBytes(input: Input): Long = input.bytes.size.toLong()

    override fun validate(context: CommandContext, input: Input): Rejection? =
        context.screenplay.existingName(input.page)?.let { Rejection(CommandProblem.PAGE_TAKEN, input.page) }

    override suspend fun apply(context: CommandContext, input: Input): Applied = withContext(context.ioDispatcher) {
        if (context.screenplay.scanExistingName(input.page) != null) return@withContext Applied.failed(Rejection(CommandProblem.PAGE_TAKEN, input.page))
        context.screenplay.restore(input.page, input.bytes)
        Applied(inverse = Invocation(RemovePage, DeletePage.Input(input.page)))
    }

    class Input(
        val page: String,
        val bytes: ByteArray,
    )
}
