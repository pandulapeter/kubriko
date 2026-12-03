/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.NoInput
import com.pandulapeter.kubrikoCreator.commands.actorTypes.FollowKotlinWords
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

/**
 * Has the Blocks follow the hand-written functions renamed outside Kubriko Creator ([FollowKotlinWords]), [SETTLING_TIME_IN_MILLISECONDS]
 * after the last change: a git checkout changes the Kotlin and the types one file at a time, and what it is about to write isn't written over.
 */
internal class KotlinWordFollower(commands: CommandExecutor, scope: CoroutineScope) {
    init {
        commands.context.blockTypes?.let { blockTypes ->
            scope.launch {
                combine(blockTypes.types, blockTypes.projectBlocks, blockTypes.wordHistory) { _, _, _ -> }.collectLatest {
                    delay(SETTLING_TIME_IN_MILLISECONDS)
                    if (!FollowKotlinWords.isNeeded(commands.context)) return@collectLatest
                    blockTypes.reload()
                    if (FollowKotlinWords.isNeeded(commands.context)) commands.dispatchIfValid(Invocation(FollowKotlinWords, NoInput))
                }
            }
        }
    }

    companion object {
        const val SETTLING_TIME_IN_MILLISECONDS = 1_000L
    }
}
