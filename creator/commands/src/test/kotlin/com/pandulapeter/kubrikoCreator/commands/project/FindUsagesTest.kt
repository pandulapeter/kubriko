/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.project

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.commands.testScope
import com.pandulapeter.kubrikoCreator.context.RelationSubject
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class FindUsagesTest {
    private val ball = ActorTypeDefinition(name = "Ball")
    private val game = ManagerTypeDefinition("Game", properties = listOf(PropertyDefinition.Number("score")))
    private val paddle = ActorTypeDefinition(
        name = "Paddle",
        events = listOf(
            EventDefinition(EventType.COLLISION, otherActorType = "Ball", blocks = listOf(BlockDefinition.ChangeNumber("score", manager = "Game"))),
            EventDefinition(EventType.EDGE_TOUCHED, blocks = listOf(BlockDefinition.GoToScene("over"))),
        ),
    )

    private suspend fun TestScope.executor(): CommandExecutor {
        val context = commandContext(ball, paddle, game)
        @OptIn(EditorMutation::class)
        context.scenes.write("main", """[{"typeId":"Ball","state":"{}"},{"typeId":"Ball","state":"{}"}]""")
        @OptIn(EditorMutation::class)
        context.scenes.write("over", "[]")
        return CommandExecutor(context, testScope())
    }

    private suspend fun CommandExecutor.find(subject: RelationSubject) = findUsages(subject)?.map { it.reference }

    @Test
    fun aTypesUsagesNameEveryPlaceWithHowManyTimesItRefersToIt() = runTest {
        assertEquals(listOf("Paddle#0 collides with Ball", "Scene main places Ball (2)"), executor().find(RelationSubject.Type("Ball")))
    }

    @Test
    fun aPropertysAndASceneUsagesAreFoundToo() = runTest {
        val executor = executor()
        assertEquals(listOf("Paddle#0.0 changes Game.score"), executor.find(RelationSubject.Property("Game", "score")))
        assertEquals(listOf("Paddle#1.0 goes to Scene over"), executor.find(RelationSubject.Scene("over")))
    }

    @Test
    fun whatIsNoLongerInTheProjectHasNone() = runTest {
        val executor = executor()
        assertNull(executor.find(RelationSubject.Type("Wall")))
        assertNull(executor.find(RelationSubject.Property("Game", "lives")))
        assertNull(executor.find(RelationSubject.Scene("nowhere")))
    }
}
