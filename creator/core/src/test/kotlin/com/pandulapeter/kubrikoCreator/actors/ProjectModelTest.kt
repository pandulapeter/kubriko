/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

class ProjectModelTest {
    private val hit = CustomEventDefinition("Hit")
    private val wobble = EventDefinition(EventType.CUSTOM_BLOCK, name = "wobble")
    private val ball = ActorTypeDefinition("Ball", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.CallBlock("wobble")))))
    private val game = ManagerTypeDefinition("Game")
    private val wall = ActorTypeDefinition("Wall")
    private val standIn = ActorTypeDefinition("project", events = listOf(wobble))
    private val model = ProjectModel.EMPTY.copy(
        types = listOf(ball, game, wall),
        definitions = DefinitionSets.EMPTY.with(DefinitionKinds.PROJECT_BLOCKS, listOf(wobble)).with(DefinitionKinds.CUSTOM_EVENTS, listOf(hit)),
    )

    @Test
    fun theProjectBlocksAreAmongTheTypesOnlyForWhatFollowsReferences() {
        assertEquals(listOf(ball, game, wall), model.types)
        assertEquals(listOf(ball, game, wall, standIn), model.typesWithProjectBlocks)
        assertEquals(listOf(ball, game, wall), model.copy(definitions = DefinitionSets.EMPTY).typesWithProjectBlocks)
    }

    @Test
    fun theTypesAsGeneratedDeclareTheProjectBlocksTheyCall() {
        assertEquals(listOf(ball.copy(events = ball.events + wobble), game, wall), model.typesAsGenerated)
    }

    @Test
    fun aPartIsFoundByItsNameAndTheStandInByItsOwn() {
        assertEquals(listOf(ball, game, standIn, null), listOf("Ball", "Game", "project", "Nobody").map { model[it] })
        assertEquals(ball to null, model.actorType("Ball") to model.actorType("Game"))
        assertEquals(game to null, model.managerType("Game") to model.managerType("Ball"))
        assertEquals(hit to null, model.customEvent("Hit") to model.customEvent("Miss"))
    }

    @Test
    fun aScopeReachesEverythingTheProjectShares() {
        val scope = model.scopeOf(wall, sceneNames = listOf("main"), audioFiles = null)
        assertEquals(listOf("wobble"), scope.customBlocks.map { it.name })
        assertEquals(setOf("Hit"), scope.customEvents.keys)
        assertEquals(listOf("main"), scope.sceneNames)
        assertEquals(listOf(game), scope.managerTypes)
    }

    @Test
    fun aChangedTypeTakesThePlaceOfTheOneOfItsNameAndANewOneIsAdded() {
        val wideBall = ball.copy(width = 5f)
        assertEquals(model.copy(types = listOf(wideBall, game, wall)), model.withType(wideBall))
        val cat = ActorTypeDefinition("Cat")
        assertEquals(model.copy(types = listOf(ball, cat, game, wall)), model.withType(cat))
    }

    @Test
    fun theStandInGivesItsCustomBlocksToTheProject() {
        assertEquals(model, model.withTypes(model.typesWithProjectBlocks))
        val spin = EventDefinition(EventType.CUSTOM_BLOCK, name = "spin")
        val changed = model.withType(standIn.copy(events = listOf(wobble, spin)))
        assertEquals(model.types, changed.types)
        assertEquals(listOf(wobble, spin), changed.projectBlocks)
        assertEquals(listOf(hit), changed.customEvents)
        assertEquals(emptyList(), model.withType(standIn.copy(events = emptyList())).projectBlocks)
    }

    @Test
    fun theFamilyIsWorkedOutOnceForEveryScopeAndAgainForAnotherProject() {
        assertSame(model.family, model.scopeOf(ball, sceneNames = null, audioFiles = null).family)
        assertEquals(listOf("Wall"), model.withType(wall.copy(parent = "Ball")).family.childrenOf("Ball"))
        assertEquals(emptyList(), model.family.childrenOf("Ball"))
    }

    @Test
    fun theBlocksOfTheTypesAndTheProjectFollowARenamedFunction() {
        fun flee(name: String) = KotlinWord(name, receiver = null, path = "Words.kt", parameters = emptyList(), sentence = "Flee")
        fun calling(name: String) = model
            .withType(wall.copy(events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.CallBlock(name))))))
            .withType(standIn.copy(events = listOf(wobble.copy(blocks = listOf(BlockDefinition.CallBlock(name))))))
        val known = KotlinWordHistory().after(listOf(flee("game.flee")))
        val renamed = calling("game.flee").copy(words = listOf(flee("game.run")), wordHistory = known.after(listOf(flee("game.run"))))
        val followed = renamed.withWordsFollowed()
        assertEquals(calling("game.run").types, followed.types)
        assertEquals(calling("game.run").projectBlocks, followed.projectBlocks)
        assertSame(followed, followed.withWordsFollowed())
    }
}
