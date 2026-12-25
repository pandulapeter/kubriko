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

import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.SimilarNames
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlocks
import com.pandulapeter.kubrikoCreator.myBlocks.MyBlocksLibrary
import kotlinx.coroutines.withContext

/**
 * Reads the user's own Blocks again, which another Kubriko Creator may have changed.
 */
public suspend fun CommandContext.refreshMyBlocks(): MyBlocks = withContext(ioDispatcher) { myBlocks.refresh() }

/**
 * Makes [change] of the library.
 */
internal suspend fun CommandContext.changeMyBlocks(change: MyBlocksLibrary.Change): MyBlocksLibrary.Outcome = withContext(ioDispatcher) { myBlocks.apply(change) }

/**
 * Why [this] change wasn't made, or null if it was.
 */
internal val MyBlocksLibrary.Outcome.rejection: Rejection?
    get() = when (this) {
        is MyBlocksLibrary.Outcome.Made -> null
        is MyBlocksLibrary.Outcome.ChangedMeanwhile -> Rejection(MyBlockProblem.CHANGED_MEANWHILE, name)
        is MyBlocksLibrary.Outcome.Unreadable -> unreadable(file)
        is MyBlocksLibrary.Outcome.NotWritten -> Rejection(MyBlockProblem.NOT_WRITTEN, path, reason)
        MyBlocksLibrary.Outcome.Busy -> Rejection(MyBlockProblem.BUSY)
    }

internal fun unreadable(file: MyBlocks.Unreadable): Rejection =
    if (file.isNewer) Rejection(MyBlockProblem.NEWER, file.name) else Rejection(MyBlockProblem.UNREADABLE, file.name, file.path)

/**
 * Why there is no Block called [name] to use.
 */
internal fun MyBlocks.missing(name: String): Rejection = unreadable.firstOrNull { it.name == name }?.let(::unreadable)
    ?: SimilarNames.rejection(MyBlockProblem.UNKNOWN, MyBlockProblem.UNKNOWN_SIMILAR, name, blocks.map { it.name }, name)
