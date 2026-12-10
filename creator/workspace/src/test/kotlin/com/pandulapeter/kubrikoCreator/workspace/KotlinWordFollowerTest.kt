/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.blockTypesController
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import java.io.IOException
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalCoroutinesApi::class)
class KotlinWordFollowerTest {
    private val sing = KotlinWord("game.sing", null, "Words.kt", emptyList(), "Sing")
    private val hum = sing.copy(qualifiedName = "game.hum")

    private fun ballCalling(word: String) = ActorTypeDefinition("Ball", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.CallBlock(word)))))

    @Test
    fun aRenameIsFollowedOnceTheFilesSettled() = runTest {
        val repository = FakeBlockTypeRepository(listOf(ballCalling("game.sing"))).apply { words = listOf(sing) }
        val blockTypes = blockTypesController(repository = repository)
        blockTypes.reload()
        KotlinWordFollower(CommandExecutor(commandContext(blockTypes = blockTypes), testScope()), testScope())
        repository.words = listOf(hum)
        blockTypes.reload()
        advanceTimeBy(KotlinWordFollower.SETTLING_TIME_IN_MILLISECONDS - 1)
        assertEquals(listOf(ballCalling("game.sing")), blockTypes.types.value)
        advanceTimeBy(2)
        runCurrent()
        assertEquals(listOf(ballCalling("game.hum")), blockTypes.types.value)
    }

    @Test
    fun whatACheckoutWroteMeanwhileIsKept() = runTest {
        val repository = FakeBlockTypeRepository(listOf(ballCalling("game.sing"))).apply { words = listOf(sing) }
        val blockTypes = blockTypesController(repository = repository)
        blockTypes.reload()
        KotlinWordFollower(CommandExecutor(commandContext(blockTypes = blockTypes), testScope()), testScope())
        repository.words = listOf(hum)
        blockTypes.reload()
        val checkedOut = ballCalling("game.hum").copy(width = 7f)
        repository.stored["Ball"] = checkedOut
        advanceTimeBy(KotlinWordFollower.SETTLING_TIME_IN_MILLISECONDS + 1)
        runCurrent()
        assertEquals(listOf(checkedOut), blockTypes.types.value)
    }

    @Test
    fun aChangeFoundWhileFollowingStartsTheWaitAgain() = runTest {
        val repository = FakeBlockTypeRepository(listOf(ballCalling("game.sing"))).apply { words = listOf(sing) }
        val blockTypes = blockTypesController(repository = repository)
        blockTypes.reload()
        KotlinWordFollower(CommandExecutor(commandContext(blockTypes = blockTypes), testScope()), testScope())
        repository.words = listOf(hum)
        blockTypes.reload()
        repository.stored["Ball"] = ballCalling("game.sing").copy(width = 7f)
        advanceTimeBy(KotlinWordFollower.SETTLING_TIME_IN_MILLISECONDS + 1)
        runCurrent()
        assertEquals(listOf(ballCalling("game.sing").copy(width = 7f)), blockTypes.types.value)
        advanceTimeBy(KotlinWordFollower.SETTLING_TIME_IN_MILLISECONDS + 1)
        runCurrent()
        assertEquals(listOf(ballCalling("game.hum").copy(width = 7f)), blockTypes.types.value)
    }

    @Test
    fun filesThatCantBeReadAreTriedLessAndLessOftenUntilTheyCan() = runTest {
        val repository = FakeBlockTypeRepository(listOf(ballCalling("game.sing"))).apply { words = listOf(sing) }
        val blockTypes = blockTypesController(repository = repository)
        blockTypes.reload()
        KotlinWordFollower(CommandExecutor(commandContext(blockTypes = blockTypes), testScope()), testScope())
        repository.words = listOf(hum)
        blockTypes.reload()
        repository.loadFailure = IOException("The disk is gone.")
        val loadsBefore = repository.loadCount
        advanceTimeBy(60 * KotlinWordFollower.SETTLING_TIME_IN_MILLISECONDS)
        runCurrent()
        assertTrue(repository.loadCount - loadsBefore in 1..10, "tried ${repository.loadCount - loadsBefore} times in a minute")
        repository.loadFailure = null
        advanceTimeBy(KotlinWordFollower.LONGEST_WAIT_IN_MILLISECONDS)
        runCurrent()
        assertEquals(listOf(ballCalling("game.hum")), blockTypes.types.value)
    }

    @Test
    fun aBuildHasTheBlocksFollowedAndWrittenFirst() = runTest {
        val repository = FakeBlockTypeRepository(listOf(ballCalling("game.sing"))).apply { words = listOf(sing) }
        val blockTypes = blockTypesController(repository = repository)
        blockTypes.reload()
        val follower = KotlinWordFollower(CommandExecutor(commandContext(blockTypes = blockTypes), testScope()), testScope())
        repository.words = listOf(hum)
        blockTypes.reload()
        assertNull(follower.awaitWritesForBuild())
        assertEquals(ballCalling("game.hum"), repository.stored["Ball"])
        assertEquals(0, testScheduler.currentTime)
    }
}
