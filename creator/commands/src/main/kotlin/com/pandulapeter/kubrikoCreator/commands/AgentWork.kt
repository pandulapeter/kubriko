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
    /**
     * The turns that run, by the conversation and the revision each began at, with what [count] was then.
     */
    private val runningTurns = HashMap<Pair<String, Int>, Long>()

    /**
     * The tool calls that run with no turn of their conversation running, by the conversation and the call, with what
     * [count] was when the agent last said anything of each.
     */
    private val runningLateCalls = HashMap<Pair<String, String>, Long>()

    /**
     * The tool calls that were dropped from [runningLateCalls] without having ended, by the conversation and the call, which
     * may still change files.
     */
    private val silentLateCalls = HashSet<Pair<String, String>>()

    /**
     * Raised by everything an agent begins, ends, or says it edits.
     */
    var count = 0L
        @Synchronized get
        private set

    /**
     * Raised by everything an agent says it edits.
     */
    var reportedEdits = 0L
        @Synchronized get
        private set

    /**
     * Whether any agent works now.
     */
    val isGoingOn: Boolean
        @Synchronized get() = runningTurns.isNotEmpty() || runningLateCalls.isNotEmpty()

    /**
     * Whether a tool call left in the background runs.
     */
    val isLateCallRunning: Boolean
        @Synchronized get() = runningLateCalls.isNotEmpty()

    /**
     * Whether a tool call left in the background neither ended nor was heard of for a whole turn ([onTurnLeft]).
     */
    val isAnyLateCallSilent: Boolean
        @Synchronized get() = silentLateCalls.isNotEmpty()

    @Synchronized
    fun onTurnBegun(conversationId: String, revision: Int) {
        runningTurns[conversationId to revision] = ++count
    }

    /**
     * Notes that a turn runs no more, nor do the conversation's late calls the agent said nothing of during it: one it
     * forgot to end would run for ever otherwise, and one that still runs is noted again with its next word
     * ([onLateCallHeardOf]). Until then it is only known to be silent ([isAnyLateCallSilent]).
     */
    @Synchronized
    fun onTurnLeft(conversationId: String, revision: Int) {
        val begun = runningTurns.remove(conversationId to revision)
        if (begun != null) {
            val silent = runningLateCalls.filter { (call, heardOf) -> call.first == conversationId && heardOf < begun }.keys
            silentLateCalls += silent
            runningLateCalls -= silent
        }
        count++
    }

    @Synchronized
    fun onLateCallHeardOf(conversationId: String, callId: String) {
        silentLateCalls -= conversationId to callId
        runningLateCalls[conversationId to callId] = ++count
    }

    @Synchronized
    fun onLateCallEnded(conversationId: String, callId: String) {
        silentLateCalls -= conversationId to callId
        runningLateCalls -= conversationId to callId
        count++
    }

    @Synchronized
    fun onEdits() {
        reportedEdits++
        count++
    }

    /**
     * Forgets the calls that went silent, once the user allowed what was found changed while they were.
     */
    @Synchronized
    fun forgetSilentLateCalls() = silentLateCalls.clear()

    /**
     * Forgets the conversation [conversationId], returning whether one of its tool calls still ran, or may have.
     */
    @Synchronized
    fun forget(conversationId: String): Boolean {
        count++
        runningTurns.keys.removeAll { it.first == conversationId }
        val wasAnySilent = silentLateCalls.removeAll { it.first == conversationId }
        return runningLateCalls.keys.removeAll { it.first == conversationId } || wasAnySilent
    }

    /**
     * Whether a turn of the conversation [conversationId] runs, or a tool call it left in the background.
     */
    @Synchronized
    fun isGoingOnIn(conversationId: String): Boolean =
        runningTurns.keys.any { it.first == conversationId } || runningLateCalls.keys.any { it.first == conversationId }
}
