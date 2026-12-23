/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.foundation

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * What one field of the user interface asked to be changed, for as long as it isn't known what came of it: a change may have to
 * wait behind one an AI client is making. Whatever makes changes tells the fields that ask for them by itself ([holding]), so
 * the callbacks in between know of nothing.
 */
public class FieldEdits {
    private val waiting = MutableStateFlow(0)

    @Volatile
    private var isLastRefused = false

    /**
     * Whether something asked for has still to be made or refused.
     */
    public val isWaiting: Boolean get() = waiting.value > 0

    /**
     * Whether something asked for has still to be made or refused, now and whenever that changes.
     */
    public val waits: Flow<Boolean> get() = waiting.map { it > 0 }.distinctUntilChanged()

    /**
     * Runs [ask], which asks for a change, or for none after all, before it returns.
     */
    public fun <T> asking(ask: () -> T): T {
        val before = askers.get()
        askers.set(before + this)
        try {
            return ask()
        } finally {
            askers.set(before)
        }
    }

    /**
     * Calls [onKnown] whenever everything that had to wait was made or refused, and nothing else is asked for while that runs.
     * What comes of a change before [asking] returns isn't told.
     */
    public suspend fun collectOutcomes(onKnown: suspend (isLastRefused: Boolean) -> Unit): Unit = waiting.drop(1).collectLatest { count ->
        if (count == 0) onKnown(isLastRefused)
    }

    private fun add() = waiting.update { it + 1 }

    private fun settle(isMade: Boolean) {
        isLastRefused = !isMade
        waiting.update { it - 1 }
    }

    public companion object {
        private val askers = ThreadLocal.withInitial { emptyList<FieldEdits>() }

        /**
         * Whether a field that is asking right now still waits for something it asked for before, so that the value it shows as
         * the current one may not be the one its next change is made to.
         */
        public val isAskingBehindOthers: Boolean get() = askers.get().any { it.isWaiting }

        /**
         * Has the fields asking right now wait until what is returned is called with whether the change they asked for was made.
         */
        public fun holding(): (isMade: Boolean) -> Unit {
            val fields = askers.get()
            fields.forEach { it.add() }
            return { isMade -> fields.forEach { it.settle(isMade) } }
        }
    }
}
