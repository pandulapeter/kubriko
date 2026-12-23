/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.assistant

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import com.pandulapeter.kubrikoCreator.commands.RunApprovals

/**
 * The gate before an agent runs the game ([RunApprovals]), given once by the workspace; null where nothing runs code.
 */
internal val LocalRunApprovals = staticCompositionLocalOf<RunApprovals?> { null }

/**
 * The run requests of the conversation whose tools are at [toolsId], and what answers one.
 */
internal class RunRequests(
    val requests: List<RunApprovals.RunRequest>,
    val onAnswer: (id: Long, isAllowed: Boolean) -> Unit,
) {
    companion object {
        val None = RunRequests(emptyList()) { _, _ -> }
    }
}

/**
 * The run requests waiting in [LocalRunApprovals] that the conversation whose tools are at [toolsId] made, answered
 * through [guard].
 */
@Composable
internal fun rememberRunRequests(toolsId: String?, guard: AnswerGuard): RunRequests {
    val approvals = LocalRunApprovals.current
    val all = approvals?.requests?.collectAsState()?.value.orEmpty()
    return remember(approvals, all, toolsId, guard) {
        RunRequests(all.filter { toolsId != null && it.origin.conversationId == toolsId }) { id, isAllowed ->
            guard.answer("run $id") { approvals?.answer(id, isAllowed) }
        }
    }
}
