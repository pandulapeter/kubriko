/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.myBlocks

import com.pandulapeter.kubrikoCreator.commands.Applied
import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.NotATool
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.commands.retainedBytesOf
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlocksLibrary
import kotlinx.serialization.KSerializer

/**
 * Changes the user's own Blocks as undoing and redoing do, only while they are as the undone change left them. Kubriko Creator's own
 * building block; not a tool.
 */
internal object ChangeMyBlocks : WriteCommand<MyBlocksLibrary.Change> {
    override val name = "change_my_blocks"
    override val description = ""
    override val inputSerializer: KSerializer<MyBlocksLibrary.Change> = NotATool("ChangeMyBlocks")

    override fun validate(context: CommandContext, input: MyBlocksLibrary.Change): Rejection? = null

    override fun retainedBytes(input: MyBlocksLibrary.Change): Long = input.put.sumOf { retainedBytesOf(it.definition) }

    override suspend fun apply(context: CommandContext, input: MyBlocksLibrary.Change): Applied {
        val outcome = context.changeMyBlocks(input)
        // Undoing a removal holds the only copy there may be, so a step that couldn't be made has to stay.
        outcome.rejection?.let { return Applied(inverse = null, failure = it, isUnchanged = true) }
        return Applied(inverse = Invocation(ChangeMyBlocks, (outcome as MyBlocksLibrary.Outcome.Made).inverse))
    }
}
