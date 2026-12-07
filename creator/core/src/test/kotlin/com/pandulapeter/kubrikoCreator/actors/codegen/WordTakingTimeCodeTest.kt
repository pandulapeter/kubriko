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
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.ActorValue
import com.pandulapeter.kubrikoCreator.actors.BlockArgument
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.KotlinWord
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.PropertyDefinition
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertFalse

class WordTakingTimeCodeTest {
    private val drift = KotlinWord("game.drift", receiver = null, path = "Words.kt", parameters = listOf(KotlinWord.Parameter(PropertyDefinition.Number("seconds"), "Float")), sentence = "Drift for {seconds}", step = "drifting")
    private val callsDrift = BlockDefinition.CallBlock("game.drift")

    private fun codeOf(vararg events: EventDefinition) =
        ManagerTypeCodeGenerator.generateManagerType(ManagerTypeDefinition("Game", events = events.toList()), "com.example.game", words = listOf(drift))

    @Test
    fun aRoutineCallsTheFunctionThenItsStepEveryFrameFromThatOneUntilItIsDone() {
        val code = codeOf(EventDefinition(EventType.ROUTINE, routine = "float", blocks = listOf(callsDrift, BlockDefinition.Log("Done"))))
        assertContains(code, "import game.drifting as drifting_\n")
        assertContains(
            code,
            "                    drift_(seconds = 0f)\n                    if (_run != _runFloatRoutineRun) return\n                    _runFloatRoutineStep = 1\n                    continue\n" +
                "                }\n                1 -> {\n                    if (drifting_(deltaTimeInMilliseconds)) return\n" +
                "                    if (_run != _runFloatRoutineRun) return\n                    _runFloatRoutineStep = 2\n                    continue\n",
        )
    }

    @Test
    fun aCustomBlockCallingItTakesTimeAndAnEventCantWaitForIt() {
        val glide = EventDefinition(EventType.CUSTOM_BLOCK, name = "glide", blocks = listOf(callsDrift))
        val code = codeOf(glide, EventDefinition(EventType.ROUTINE, routine = "float", blocks = listOf(BlockDefinition.CallBlock("glide"))), EventDefinition(EventType.EVERY_FRAME, blocks = listOf(callsDrift)))
        assertContains(code, "    private fun _glideBlock(deltaTimeInMilliseconds: Int) {\n")
        assertContains(code, "if (drifting_(deltaTimeInMilliseconds)) return")
        assertContains(code, "    private fun onEveryFrame(deltaTimeInMilliseconds: Int) {\n        // This Block takes time, so it only works in a routine, or in a custom Block a routine calls.\n")
    }

    @Test
    fun withNoActorToGiveItNothingIsCalledAndNothingWaits() {
        val watch = KotlinWord("game.watch", receiver = null, path = "Words.kt", parameters = listOf(KotlinWord.Parameter(PropertyDefinition.Actor("who"), "Guard")), sentence = "Watch {who}", step = "watching")
        val guard = ActorTypeDefinition("Guard", events = listOf(EventDefinition(EventType.ROUTINE, routine = "look", blocks = listOf(BlockDefinition.CallBlock("game.watch", arguments = listOf(BlockArgument.Actor("who", ActorValue.OTHER)))))))
        val code = ActorTypeCodeGenerator.generateActorType(guard, "com.example.game", families = GeneratedFamilies(listOf(guard), emptyList(), emptySet(), ActorTypeFamily(listOf(guard)), words = listOf(watch)))
        assertContains(code, "// There is no Actor here to give watch.")
        assertFalse("watching_" in code)
        assertFalse("import game.watch" in code)
    }
}
