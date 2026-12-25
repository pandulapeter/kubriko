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
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.WriteCommand
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlocksLibrary
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One of the user's own Blocks taken out of the library. Its copies stay in the projects that use it.
 */
public object RemoveFromMyBlocks : WriteCommand<RemoveFromMyBlocks.Input> {
    override val name: String = "remove_from_my_blocks"
    override val inputSerializer: KSerializer<Input> = Input.serializer()

    override fun validate(context: CommandContext, input: Input): Rejection? {
        val library = context.myBlocks.state.value
        if (library[input.name] == null) return library.missing(input.name)
        return library.callersOf(input.name).firstOrNull()?.let { Rejection(MyBlockProblem.CALLED, input.name, it.name) }
    }

    override fun retainedBytes(input: Input): Long = 0

    override suspend fun apply(context: CommandContext, input: Input): Applied {
        val library = context.refreshMyBlocks()
        validate(context, input)?.let { return Applied.failed(it) }
        return ChangeMyBlocks.apply(context, MyBlocksLibrary.Change(remove = setOf(input.name), expected = mapOf(input.name to checkNotNull(library[input.name]).version)))
    }

    @Serializable
    public data class Input(
        @SerialName("name") val name: String,
    )
}
