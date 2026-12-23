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

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class FieldEditsTest {
    private val edits = FieldEdits()

    @Test
    fun aFieldWaitsForWhatItAskedForAndNotForWhatNobodyDid() {
        val ofNobody = FieldEdits.holding()
        assertFalse(edits.isWaiting)
        val settle = edits.asking { FieldEdits.holding() }
        assertTrue(edits.isWaiting)
        ofNobody(true)
        assertTrue(edits.isWaiting)
        settle(true)
        assertFalse(edits.isWaiting)
    }

    @Test
    fun aFieldInsideAnotherWaitsWithIt() {
        val outer = FieldEdits()
        val settle = outer.asking { edits.asking { FieldEdits.holding() } }
        assertTrue(outer.isWaiting && edits.isWaiting)
        settle(false)
        assertFalse(outer.isWaiting || edits.isWaiting)
    }

    @Test
    fun whatCameOfTheLastChangeIsToldOnceNothingWaits() = runTest {
        val outcomes = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { edits.collectOutcomes { outcomes += it } }
        val first = edits.asking { FieldEdits.holding() }
        val second = edits.asking {
            assertTrue(FieldEdits.isAskingBehindOthers)
            FieldEdits.holding()
        }
        first(true)
        assertEquals(emptyList(), outcomes)
        second(false)
        assertEquals(listOf(true), outcomes)
        edits.asking {
            assertFalse(FieldEdits.isAskingBehindOthers)
            FieldEdits.holding()
        }(true)
        assertEquals(listOf(true, false), outcomes)
    }
}
