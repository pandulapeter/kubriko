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

import com.agentclientprotocol.protocol.AcpExpectedError
import com.agentclientprotocol.protocol.AcpRequestCancelledException
import com.agentclientprotocol.protocol.JsonRpcException
import com.agentclientprotocol.rpc.JsonRpcErrorCode

/**
 * Whether this is the agent's `authRequired` error, which an agent answers with until the user signs in.
 */
internal fun Throwable.isAuthRequired() = hasCode(JsonRpcErrorCode.AUTH_REQUIRED)

/**
 * Whether this is the agent's `resourceNotFound` error, which it answers with when it doesn't have the conversation asked for.
 */
internal fun Throwable.isNotFound() = hasCode(JsonRpcErrorCode.RESOURCE_NOT_FOUND)

/**
 * Whether the agent answered a request with this error, which the SDK gives as one of its own for some codes.
 */
internal fun Throwable.isAgentError() = this is JsonRpcException || this is AcpExpectedError || this is AcpRequestCancelledException

private fun Throwable.hasCode(code: JsonRpcErrorCode) = generateSequence(this) { it.cause }.any { it is JsonRpcException && it.code == code.code }
