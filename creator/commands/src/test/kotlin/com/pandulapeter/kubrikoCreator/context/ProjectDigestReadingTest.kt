/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomEventDefinition
import com.pandulapeter.kubrikoCreator.commands.blockTypesController
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import com.pandulapeter.kubrikoCreator.testing.putCustomEvent
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

@OptIn(EditorMutation::class, ExperimentalCoroutinesApi::class)
class ProjectDigestReadingTest {

    @Test
    fun aChangeWhileTheScenesAreReadIsLeftOutWhole() = runTest {
        val blockTypes = blockTypesController(ActorTypeDefinition("Ball"))
        val context = commandContext(blockTypes = blockTypes, ioDispatcher = StandardTestDispatcher(testScheduler))
        fun namesIn(digest: ProjectDigest) = digest.actorTypes.map { it.name } to digest.customEvents.map { it.name }
        val digest = async(start = CoroutineStart.UNDISPATCHED) { context.projectDigest() }
        blockTypes.put(ActorTypeDefinition("Cat"))
        blockTypes.putCustomEvent(CustomEventDefinition("Hit"))
        advanceUntilIdle()
        assertEquals(listOf("Ball") to emptyList<String>(), namesIn(digest.await()))
        assertEquals(listOf("Ball", "Cat") to listOf("Hit"), namesIn(context.projectDigest()))
    }
}
