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
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.ManagerTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.ScreenPosition
import com.pandulapeter.kubrikoCreator.actors.ScreenTextDefinition
import com.pandulapeter.kubrikoCreator.commands.actorTypes.EditBlock
import com.pandulapeter.kubrikoCreator.commands.managerTypes.EditText
import com.pandulapeter.kubrikoCreator.commands.scenes.SetSceneSettings
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull

class FieldMergingTest {
    private val ball = ActorTypeDefinition(name = "Ball", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(velocity(1f, 1f)))))
    private val game = ManagerTypeDefinition(name = "Game", texts = listOf(ScreenTextDefinition("Score")))

    @Test
    fun typingIntoOneFieldOfABlockIsOneStepButAnotherFieldOrAChoiceIsAnother() = runTest {
        val context = commandContext(ball)
        val executor = CommandExecutor(context, testScope())
        listOf(2f, 23f).forEach { executor.execute(editBlock(velocity(it, 1f))) }
        listOf(4f, 45f).forEach { executor.execute(editBlock(velocity(23f, it))) }
        assertEquals(2, executor.history.value.undoable.size)
        listOf(5f, 6f).forEach { executor.execute(editBlock(velocity(5f, it), isTyped = false)) }
        assertEquals(4, executor.history.value.undoable.size)
        executor.undo()
        executor.undo()
        executor.undo()
        assertEquals(velocity(23f, 1f), context.blockTypes!!.actorType("Ball")!!.events[0].blocks[0])
    }

    @Test
    fun typingIntoOneFieldOfATextIsOneStepButAnotherFieldOrAChoiceIsAnother() = runTest {
        val context = commandContext(game)
        val executor = CommandExecutor(context, testScope())
        listOf("Sc", "Scores").forEach { executor.execute(editText(ScreenTextDefinition(it))) }
        listOf(30f, 32f).forEach { executor.execute(editText(ScreenTextDefinition("Scores", size = it))) }
        assertEquals(2, executor.history.value.undoable.size)
        ScreenPosition.entries.take(2).forEach { executor.execute(editText(ScreenTextDefinition("Scores", it, size = 32f), isTyped = false)) }
        assertEquals(4, executor.history.value.undoable.size)
        executor.undo()
        executor.undo()
        executor.undo()
        assertEquals(ScreenTextDefinition("Scores"), context.blockTypes!!.managerType("Game")!!.texts.single())
    }

    @Test
    fun aSceneSettingIsMergedOnlyWhileTyped() {
        assertNotNull(SetSceneSettings.mergeKey(SetSceneSettings.Input("main", width = 10f)))
        assertNull(SetSceneSettings.mergeKey(SetSceneSettings.Input("main", music = "files/music/theme.mp3")), "Each music chosen is a step of its own.")
        assertNull(SetSceneSettings.mergeKey(SetSceneSettings.Input("main", fitsView = true)), "Each flip of a switch is a step of its own.")
    }

    private fun velocity(x: Float, y: Float) = BlockDefinition.SetVelocity(NumberValue.Fixed(x), NumberValue.Fixed(y))

    private fun editBlock(block: BlockDefinition, isTyped: Boolean = true) = Invocation(EditBlock, EditBlock.Input("Ball", 0, 0, block, isTyped))

    private fun editText(text: ScreenTextDefinition, isTyped: Boolean = true) = Invocation(EditText, EditText.Input("Game", 0, text, isTyped))
}
