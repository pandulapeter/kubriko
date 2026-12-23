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

/**
 * Keeps the second click of a double click from answering the card that took the answered one's place, which the user
 * can't have read yet: right after an answer, one to anything else is ignored.
 *
 * @param clock The time in milliseconds, from any start.
 */
internal class AnswerGuard(private val clock: () -> Long = { System.nanoTime() / 1_000_000 }) {
    private var answered: Any? = null
    private var answeredAt = 0L

    /**
     * Runs [send], which answers what [key] names, unless something else was answered a moment ago.
     */
    fun answer(key: Any, send: () -> Unit) {
        val now = clock()
        if (answered != null && answered != key && now - answeredAt < DOUBLE_CLICK_IN_MILLISECONDS) return
        answered = key
        answeredAt = now
        send()
    }

    companion object {
        /**
         * How long a card that replaced an answered one takes no answer.
         */
        const val DOUBLE_CLICK_IN_MILLISECONDS = 600L
    }
}
