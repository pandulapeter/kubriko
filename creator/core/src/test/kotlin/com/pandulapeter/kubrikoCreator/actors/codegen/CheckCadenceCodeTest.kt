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
    fun anExpensiveConditionIsCheckedEveryQuarterOfASecondFromARandomMomentOn() {
        assertContains(
            codeOf(ifSees, BlockDefinition.End),
            """
            |    private var _check1Answer = false
            |    private var _check1RemainingInMilliseconds = Int.MIN_VALUE
            |
            |    private fun onEveryFrame(deltaTimeInMilliseconds: Int) {
            |        if (_check1RemainingInMilliseconds > 0) _check1RemainingInMilliseconds -= deltaTimeInMilliseconds
            |        if (_check1RemainingInMilliseconds <= 0) {
            |            _check1RemainingInMilliseconds = (250f * (if (_check1RemainingInMilliseconds == Int.MIN_VALUE) KubrikoWiring.random.nextFloat() else 1f)).toInt()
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
        assertContains(codeOf(BlockDefinition.If(ConditionDefinition.Chance(), checkedEvery = NumberValue.Fixed(2f))), "(2000f * ")
        assertFalse("_check" in codeOf(ifSees.copy(checkedEvery = NumberValue.Fixed(0f))))
    }

    @Test
    fun aConditionCheckedSeveralTimesAFrameOrNotOnEveryFrameKeepsNoAnswer() {
        assertFalse("_check" in codeOf(BlockDefinition.Repeat(NumberValue.Fixed(2f)), ifSees, BlockDefinition.End, BlockDefinition.End))
        assertFalse("_check" in codeOf(ifSees, type = EventType.GAME_STARTED))
    }

    @Test
    fun eachConditionKeepsItsOwnAnswer() {
        val code = codeOf(ifSees, BlockDefinition.End, ifSees, BlockDefinition.End)
        assertContains(code, "if (_check1Answer) {")
        assertContains(code, "if (_check2Answer) {")
    }
}
