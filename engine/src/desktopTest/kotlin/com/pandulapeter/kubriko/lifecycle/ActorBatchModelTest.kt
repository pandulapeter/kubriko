/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.lifecycle

import com.pandulapeter.kubriko.testFixtures.applyAsOneBatch
import com.pandulapeter.kubriko.testFixtures.awaitCondition
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import com.pandulapeter.kubriko.testFixtures.recordingUncaughtExceptions
import org.junit.Assume
import kotlin.random.Random
import kotlin.test.Test

/**
 * [ActorBatchModelCheck] on the engine's own threads, and with failing callbacks. `KUBRIKO_STRESS=1` tries many more seeds; a failure
 * message starts with the one that reproduces it.
 */
class ActorBatchModelTest {

    private fun check(seed: Int) = recordingUncaughtExceptions { recorded ->
        newManualKubriko().use { instance ->
            ActorBatchModelCheck(
                actorManager = instance.actorManager,
                isThrowing = true,
                tick = { instance.tick() },
                applyAsOneBatch = { name, operations -> instance.actorManager.applyAsOneBatch(name, operations) },
                dispose = { failedBatchCount ->
                    // Each such batch rethrows its first failure, on another thread.
                    awaitCondition { recorded.size == failedBatchCount }
                    instance.dispose()
                },
            ).run(seed)
        }
    }

    @Test
    fun everyBatchDoesWhatTheRulesSay() = (0 until 20).forEach(::check)

    @Test
    fun everyBatchEverDoesWhatTheRulesSay() {
        Assume.assumeTrue(System.getenv("KUBRIKO_STRESS") == "1")
        val firstSeed = Random.nextInt(1_000_000)
        repeat(500) { check(firstSeed + it) }
    }
}
