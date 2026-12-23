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

import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.serialization.KSerializer

/**
 * Scans the project again and changes nothing: the part of a change made as one step ([CompositeCommand]) between one that
 * makes a file and one that uses it, which finds only the files scanned.
 */
@OptIn(EditorMutation::class)
internal object RescanFiles : WriteCommand<Unit> {
    override val name = "rescan_files"
    override val description = ""
    override val inputSerializer: KSerializer<Unit> = NotATool("RescanFiles")

    override fun target(context: CommandContext, input: Unit) = CommandTarget.Project

    override fun targets(context: CommandContext, input: Unit): Set<CommandTarget> = emptySet()

    override fun retainedBytes(input: Unit): Long = 0L

    override fun validate(context: CommandContext, input: Unit): Rejection? = null

    override suspend fun apply(context: CommandContext, input: Unit): Applied {
        context.rescanFiles()
        return Applied(inverse = null, isUnchanged = true)
    }
}
