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

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypesController
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypesListener
import com.pandulapeter.kubrikoCreator.actors.store.FailedWrite
import com.pandulapeter.kubrikoCreator.commands.actorTypes.CreateActorType
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

/**
 * Commands called while the block-built types are still being read for the first time, as an AI client connecting as
 * the project opens calls them.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class CommandsBeforeLoadTest {
    private val repository = FakeBlockTypeRepository(listOf(ActorTypeDefinition("Ball")))

    /**
     * An executor whose types are read only once the test's scheduler runs, so a call started at once comes before them.
     */
    private fun TestScope.executor(): CommandExecutor {
        val blockTypes = BlockTypesController(
            repository = repository,
            scope = testScope(),
            ioDispatcher = StandardTestDispatcher(testScheduler),
            listener = object : BlockTypesListener {
                override fun onSaved(haveTypesChanged: Boolean) = Unit

                override fun onSaveFailed(failure: FailedWrite) = Unit
            },
        )
        return CommandExecutor(context = commandContext(blockTypes = blockTypes), scope = testScope())
    }

    private fun createActorType(name: String) = buildJsonObject { put("name", JsonPrimitive(name)) }

    @Test
    fun aTypeCreatedBeforeTheTypesAreReadIsKeptWithThem() = runTest {
        val executor = executor()
        val created = async(start = CoroutineStart.UNDISPATCHED) { executor.call(CreateActorType.name, createActorType("Spark")) }
        advanceUntilIdle()
        assertIs<CommandOutcome.Success>(created.await())
        val blockTypes = executor.context.blockTypes!!
        assertEquals(listOf("Ball", "Spark"), blockTypes.actorTypes.value.map { it.name })
        assertTrue(blockTypes.awaitWrites())
        assertEquals(setOf("Ball", "Spark"), repository.stored.keys)
    }

    @Test
    fun aTypeCreatedBeforeTheTypesAreReadCannotTakeTheNameOfOneOnDisk() = runTest {
        val executor = executor()
        val created = async(start = CoroutineStart.UNDISPATCHED) { executor.call(CreateActorType.name, createActorType("Ball")) }
        advanceUntilIdle()
        assertIs<CommandOutcome.Rejected>(created.await())
    }
}
