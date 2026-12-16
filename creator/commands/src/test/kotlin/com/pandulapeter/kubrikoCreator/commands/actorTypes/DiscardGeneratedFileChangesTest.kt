/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.store.BlockTypeFileProblem
import com.pandulapeter.kubrikoCreator.actors.store.UnreadableBlockTypeFile
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.commands.blockTypesController
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class DiscardGeneratedFileChangesTest {
    private val ball = ActorTypeDefinition(name = "Ball")

    @Test
    fun aGeneratedFileChangedByHandIsDiscardedForGood() = runTest {
        val repository = FakeBlockTypeRepository(listOf(ball)).apply { supportFilesChangedByHand = setOf("GeneratedScenes") }
        val context = commandContext(blockTypes = blockTypesController(repository = repository))
        val input = DiscardGeneratedFileChanges.Input("GeneratedScenes")
        assertNull(DiscardGeneratedFileChanges.validate(context, input))
        assertNull(DiscardGeneratedFileChanges.apply(context, input).inverse)
        assertEquals("regenerate overwriting GeneratedScenes", repository.writes.last())
        assertEquals(Rejection(CommandProblem.NOT_CHANGED_BY_HAND, "GeneratedScenes"), DiscardGeneratedFileChanges.validate(context, input))
    }

    @Test
    fun nothingIsDiscardedWhileADefinitionThatCannotBeReadStopsTheCodeFromBeingWritten() = runTest {
        val repository = FakeBlockTypeRepository(listOf(ball)).apply {
            supportFilesChangedByHand = setOf("GeneratedScenes")
            changedByHand = setOf("Ball")
        }
        val context = commandContext(blockTypes = blockTypesController(repository = repository))
        repository.unreadableFiles = listOf(UnreadableBlockTypeFile(".kubriko/actors/Paddle.json", BlockTypeFileProblem.Unparsable("Cut short.")))
        context.requireBlockTypes.reload()
        val paused = Rejection(CommandProblem.GENERATED_CODE_PAUSED, ".kubriko/actors/Paddle.json")
        assertEquals(paused, DiscardGeneratedFileChanges.validate(context, DiscardGeneratedFileChanges.Input("GeneratedScenes")))
        assertEquals(paused, DiscardChangesMadeByHand.validate(context, DiscardChangesMadeByHand.Input("Ball")))
    }

    @Test
    fun aGeneratedFileNotChangedByHandIsRefused() = runTest {
        val context = commandContext(ball)
        assertEquals(Rejection(CommandProblem.NOT_CHANGED_BY_HAND, "KubrikoWiring"), DiscardGeneratedFileChanges.validate(context, DiscardGeneratedFileChanges.Input("KubrikoWiring")))
    }

    @Test
    fun aNameThatIsNotAGeneratedFileEveryProjectHasIsRefused() = runTest {
        val repository = FakeBlockTypeRepository(listOf(ball)).apply { changedByHand = setOf("Ball") }
        val context = commandContext(blockTypes = blockTypesController(repository = repository))
        assertEquals(Rejection(CommandProblem.NOT_A_GENERATED_FILE, "Ball"), DiscardGeneratedFileChanges.validate(context, DiscardGeneratedFileChanges.Input("Ball")))
        assertEquals(Rejection(CommandProblem.NO_ACTOR_TYPES), DiscardGeneratedFileChanges.validate(commandContext(blockTypes = null), DiscardGeneratedFileChanges.Input("GeneratedScenes")))
    }
}
