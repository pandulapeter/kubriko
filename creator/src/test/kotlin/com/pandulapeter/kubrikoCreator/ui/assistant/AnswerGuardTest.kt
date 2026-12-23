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

import kotlin.test.Test
import kotlin.test.assertEquals

class AnswerGuardTest {
    private var now = 10_000L
    private val guard = AnswerGuard { now }
    private val answered = mutableListOf<String>()

    private fun answer(key: String) = guard.answer(key) { answered += key }

    @Test
    fun aClickRightAfterAnAnswerDoesNotAnswerSomethingElse() {
        answer("first")
        now += AnswerGuard.DOUBLE_CLICK_IN_MILLISECONDS - 1
        answer("second")
        assertEquals(listOf("first"), answered)
        now += 1
        answer("second")
        assertEquals(listOf("first", "second"), answered)
    }

    @Test
    fun theSameCardTakesAnotherAnswerAtOnceAndHoldsUpTheNextOneFromThen() {
        answer("first")
        now += 500
        answer("first")
        now += 500
        answer("second")
        assertEquals(listOf("first", "first"), answered)
    }
}
