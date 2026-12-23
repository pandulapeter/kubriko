/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ai.assistant

import com.agentclientprotocol.agent.AgentInfo
import com.agentclientprotocol.client.Client
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.withContext
import kotlin.time.TimeMark

/**
 * An agent's process that answered `initialize` ([AgentConnector]).
 *
 * @param scope Where everything that talks to the process runs.
 * @param outputEnded Completed once the agent's output ends, which a crashing process's does a moment before it exits.
 */
internal class AgentConnection(
    val channel: AgentChannel,
    val scope: CoroutineScope,
    val client: Client,
    val info: AgentInfo,
    val errorReader: Job,
    val startedAt: TimeMark,
    val outputEnded: Deferred<Unit>,
) {
    suspend fun shutDown(ioDispatcher: CoroutineDispatcher) {
        scope.cancel()
        withContext(ioDispatcher + NonCancellable) { channel.stop() }
    }
}
