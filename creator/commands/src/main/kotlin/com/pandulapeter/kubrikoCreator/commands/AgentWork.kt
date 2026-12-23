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

/**
 * Which conversations' agents work on the project right now, in a turn or in a tool call left running after one, and
 * whether any did since a moment ([count]), for when the files can't tell ([RunApprovals]).
 */
internal class AgentWork {
    private val runningTurns = HashSet<Pair<String, Int>>()

    /**
     * The tool calls that run with no turn of their conversation running, by the conversation and the call.
     */
    private val runningLateCalls = HashSet<Pair<String, String>>()

    /**
     * Raised by everything an agent begins, ends, or says it edits.
     */
    var count = 0L
        @Synchronized get
        private set

    /**
     * Whether any agent works now.
     */
    val isGoingOn: Boolean
        @Synchronized get() = runningTurns.isNotEmpty() || runningLateCalls.isNotEmpty()

    @Synchronized
    fun onTurnBegun(conversationId: String, revision: Int) {
        runningTurns += conversationId to revision
        count++
    }

    @Synchronized
    fun onTurnLeft(conversationId: String, revision: Int) {
        runningTurns -= conversationId to revision
        count++
    }

    @Synchronized
    fun onLateCallBegun(conversationId: String, callId: String) {
        runningLateCalls += conversationId to callId
        count++
    }

    @Synchronized
    fun onLateCallEnded(conversationId: String, callId: String) {
        runningLateCalls -= conversationId to callId
        count++
    }

    @Synchronized
    fun onEdits() {
        count++
    }

    /**
     * Forgets the conversation [conversationId], returning whether one of its tool calls still ran.
     */
    @Synchronized
    fun forget(conversationId: String): Boolean {
        count++
        runningTurns.removeAll { it.first == conversationId }
        return runningLateCalls.removeAll { it.first == conversationId }
    }

    /**
     * Whether a turn of the conversation [conversationId] runs, or a tool call it left in the background.
     */
    @Synchronized
    fun isGoingOnIn(conversationId: String): Boolean =
        runningTurns.any { it.first == conversationId } || runningLateCalls.any { it.first == conversationId }

    /**
     * Whether an agent works now or did since the [count] was [earlier].
     */
    @Synchronized
    fun hasGoneOnSince(earlier: Long): Boolean = isGoingOn || count != earlier
}
