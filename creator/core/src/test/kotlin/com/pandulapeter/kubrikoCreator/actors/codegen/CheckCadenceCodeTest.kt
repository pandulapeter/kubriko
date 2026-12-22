/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.codegen

import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.ConditionDefinition
import com.pandulapeter.kubrikoCreator.actors.CustomBlockResult
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class CheckCadenceCodeTest {
    private val sees = KotlinWord("game.sees", receiver = null, path = "Words.kt", parameters = emptyList(), sentence = "it sees", result = CustomBlockResult.TOGGLE, isExpensive = true)
    private val ifSees = BlockDefinition.If(ConditionDefinition.Result("game.sees"))

    private fun codeOf(vararg blocks: BlockDefinition, type: EventType = EventType.EVERY_FRAME) = ManagerTypeCodeGenerator.generateManagerType(
        ManagerTypeDefinition("Game", events = listOf(EventDefinition(type, blocks = blocks.toList()))),
        "com.example.game",
        words = listOf(sees),
    )

    @Test
    fun anExpensiveConditionIsCheckedEveryQuarterOfASecondOrWhileTheSceneIsNew() {
        assertContains(
            codeOf(ifSees, BlockDefinition.End),
            """
            |    private var _check1Answer = false
            |    private var _check1Time = Long.MIN_VALUE
            |
            |    private fun onEveryFrame(deltaTimeInMilliseconds: Int) {
            |        if (_checkClock >= _check1Time || _checkClock < _sceneSettles) {
            |            _check1Time = _nextCheck(_check1Time, 250f)
            |            _check1Answer = sees_()
            |        }
            |        if (_check1Answer) {
            |        }
            |    }
            """.trimMargin(),
        )
    }

    @Test
    fun anyConditionCanHaveACadenceAndAnExpensiveOneNone() {
        assertContains(codeOf(BlockDefinition.If(ConditionDefinition.Chance(), checkedEvery = NumberValue.Fixed(2f))), "_nextCheck(_check1Time, 2000f)")
        assertFalse("_check" in codeOf(ifSees.copy(checkedEvery = NumberValue.Fixed(0f))))
    }

    @Test
    fun aConditionCheckedSeveralTimesAFrameOrNotOnEveryFrameKeepsNoAnswer() {
        assertFalse("_check" in codeOf(BlockDefinition.Repeat(NumberValue.Fixed(2f)), ifSees, BlockDefinition.End, BlockDefinition.End))
        assertFalse("_check" in codeOf(ifSees, type = EventType.GAME_STARTED))
    }

    @Test
    fun anActorTypesClockIsCountedOnceAFrameWhereverItsEventRuns() {
        val parent = ActorTypeDefinition("Animal", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.If(checkedEvery = NumberValue.Fixed(1f)), BlockDefinition.End))))
        val repeating = listOf(BlockDefinition.Repeat(NumberValue.Fixed(4f)), BlockDefinition.RunParentEvent, BlockDefinition.End)
        val child = ActorTypeDefinition("Dog", parent = "Animal", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = repeating)))
        val types = listOf(parent, child)
        val code = types.joinToString("") { ActorTypeCodeGenerator.generateActorType(it, "com.example.game", types.map { type -> type.name }, actorTypes = types) }
        assertEquals(1, Regex("_checkClock \\+= ").findAll(code).count())
        assertFalse("_sceneSettles" in code)
    }

    @Test
    fun eachConditionKeepsItsOwnAnswer() {
        val code = codeOf(ifSees, BlockDefinition.End, ifSees, BlockDefinition.End)
        assertContains(code, "if (_check1Answer) {")
        assertContains(code, "if (_check2Answer) {")
    }

    @Test
    fun aConditionWatchedForBecomingTrueRunsItsBlocksOnlyOnTheFrameItTurnsTrue() {
        val paused = BlockDefinition.If(ConditionDefinition.Paused(), whenBecomesTrue = true)
        val code = codeOf(paused, BlockDefinition.Log("Paused"), BlockDefinition.End)
        assertContains(code, "    private var _check1Answer = false\n    private var _check1Scene = -1\n\n")
        assertFalse("_check1Time" in code)
        assertContains(code, "        _check1Scene = generatedScenes.sceneChanges\n        _check1Answer = generatedScenes.isSceneSettled && (")
        assertContains(code, "\n        if (_check1Answer && !_check1Was) {\n            if (KubrikoWiring.isLoggingEnabled) \"Paused\"")
    }

    @Test
    fun aConditionCheckedEverySoOftenIsWatchedForBecomingTrueAtThatCadence() {
        val code = codeOf(ifSees.copy(whenBecomesTrue = true), BlockDefinition.End)
        assertContains(
            code,
            """
            |        val _check1Was = _check1Answer && _check1Scene == generatedScenes.sceneChanges
            |        _check1Scene = generatedScenes.sceneChanges
            |        if (_checkClock >= _check1Time || _checkClock < _sceneSettles) {
            |            _check1Time = _nextCheck(_check1Time, 250f)
            |            _check1Answer = generatedScenes.isSceneSettled && (sees_())
            |        }
            |        if (_check1Answer && !_check1Was) {
            """.trimMargin(),
        )
    }

    @Test
    fun whereNothingIsWatchedAConditionIsCheckedEachTimeTheBlockRuns() {
        val watched = BlockDefinition.If(ConditionDefinition.Paused(), whenBecomesTrue = true)
        listOf(codeOf(BlockDefinition.Repeat(NumberValue.Fixed(2f)), watched, BlockDefinition.End, BlockDefinition.End), codeOf(watched, BlockDefinition.End, type = EventType.GAME_STARTED)).forEach { code ->
            assertFalse("_check" in code)
            assertContains(code, "// Only as it becomes true works only every frame, outside repeat and With Actors sections, so this if Block checks each time.\n")
        }
    }

    @Test
    fun aManagerTypeWatchesForBecomingTrueAfreshInEachScene() {
        val code = codeOf(BlockDefinition.If(ConditionDefinition.Paused(), whenBecomesTrue = true), BlockDefinition.End)
        assertContains(code, "    private var _check1Scene = -1\n")
        assertContains(code, "        val _check1Was = _check1Answer && _check1Scene == generatedScenes.sceneChanges\n        _check1Scene = generatedScenes.sceneChanges\n")
    }
}
