/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.creatorSession.implementation

import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class RunningGameTest {
    private val entryPoint = TestEntryPoint()
    private val game = RunningGame { entryPoint }

    @Test
    fun whatEveryInstanceTellsIsToldTheFirstOnesFirst() = newManualKubriko().use { first ->
        newManualKubriko().use { second ->
            newManualKubriko().use { failing ->
                entryPoint.instances = listOf(failing.kubriko, first.kubriko, second.kubriko)
                entryPoint.told = {
                    when (it) {
                        first.kubriko -> mapOf("beat" to "Opening", "line" to "Hello")
                        second.kubriko -> mapOf("score" to "3", "beat" to "Ending")
                        else -> error("boom")
                    }
                }
                assertEquals(listOf("beat" to "Opening", "line" to "Hello", "score" to "3"), game.describe()?.toList())
            }
        }
    }

    @Test
    fun aGameWithNothingToTellTellsNothingAndOneNotReportingItsInstancesTellsSo() = newManualKubriko().use { instance ->
        entryPoint.instances = listOf(instance.kubriko)
        assertEquals(emptyMap(), game.describe())
        entryPoint.instances = null
        assertNull(game.describe())
        assertNull(RunningGame { null }.describe())
    }
}
