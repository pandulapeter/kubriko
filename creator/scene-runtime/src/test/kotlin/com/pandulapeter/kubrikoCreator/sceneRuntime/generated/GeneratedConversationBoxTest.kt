/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.generated

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.pandulapeter.kubriko.actor.body.BoxBody
import com.pandulapeter.kubriko.actor.traits.Positionable
import com.pandulapeter.kubriko.helpers.extensions.get
import com.pandulapeter.kubriko.helpers.extensions.sceneUnit
import com.pandulapeter.kubriko.manager.ViewportManager
import com.pandulapeter.kubriko.testFixtures.ManualKubriko
import com.pandulapeter.kubriko.testFixtures.awaitProcessed
import com.pandulapeter.kubriko.testFixtures.newManualKubriko
import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneSize
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Shows the text box of a generated game's conversations, as `codegen/GeneratedConversationBox.kt` among core's resources has it.
 */
@OptIn(ExperimentalTestApi::class)
class GeneratedConversationBoxTest {

    /**
     * Asks one question, and then says what was chosen.
     */
    private class Asking : GeneratedDialogue(isInSceneEditor = false) {
        override val sceneNumber = 0
        private var chosen = 0

        override fun play(conversation: String, deltaTimeInMilliseconds: Int) {
            when (_routineStep) {
                0 -> {
                    _say(GeneratedLine("What do you want here, at this hour, with that on your back?", speakerOf("Smith")), isBeforeChoices = true)
                    _routineStep = 1
                }
                1 -> if (_isSaid()) {
                    _addChoice(0, GeneratedLine("Two horseshoes"))
                    _addChoice(1, GeneratedLine("Nothing"))
                    _offer()
                    _routineStep = 2
                }
                2 -> {
                    chosen = _chosen()
                    if (chosen >= 0) {
                        _say(GeneratedLine("Chosen: $chosen"))
                        _routineStep = 3
                    }
                }
                else -> if (_isSaid()) _routineStep = -1
            }
        }

        override fun castOf(conversation: String): List<String> = emptyList()

        override fun speakerOf(member: String) = GeneratedLineSpeaker("The old smith", "smith")
    }

    private fun showingBox(width: Int = 900, checks: ComposeUiTest.(ManualKubriko, Asking) -> Unit) = uiTest(width = width, height = 500) {
        val dialogue = Asking()
        newManualKubriko(GeneratedCast(), dialogue).use { game ->
            showing {
                Box(
                    modifier = Modifier.fillMaxSize().background(Color(0xFF204030)),
                ) {
                    if (dialogue.showsTextBox) {
                        GeneratedConversationBox(dialogue, WindowInsets(0)) { Box(modifier = Modifier.fillMaxSize().background(Color(0xFFF0A030))) }
                    }
                }
            }
            dialogue.start("Asking")
            game.tick(count = 30)
            waitForIdle()
            checks(game, dialogue)
        }
    }

    @Test
    fun aTapSaysTheRestOfALineAndPicksAChoice() = showingBox { game, dialogue ->
        saveSnapshot("conversation-box-saying")
        onNodeWithText("The old smith").assertExists()
        assertEquals(true, dialogue.saidPart < 1f)
        onNodeWithText("What do you want here", substring = true).performClick()
        game.tick(count = 2)
        waitForIdle()
        assertEquals(1f, dialogue.saidPart)
        saveSnapshot("conversation-box-choices")
        onNodeWithText("What do you want here", substring = true).performClick()
        game.tick(count = 2)
        waitForIdle()
        onNodeWithText("Nothing").performClick()
        game.tick(count = 2)
        waitForIdle()
        onNodeWithText("Chosen: 1").assertExists()
        onNodeWithText("Nothing").assertDoesNotExist()
    }

    @Test
    fun aNarrowGameShowsItAcrossItsWidth() = showingBox(width = 320) { game, dialogue ->
        dialogue.advance()
        game.tick(count = 2)
        waitForIdle()
        saveSnapshot("conversation-box-narrow")
        onNodeWithText("Two horseshoes").assertExists()
    }

    @Test
    fun aRemarkFollowsItsActor() = uiTest(width = 600, height = 400) {
        val dialogue = Asking()
        val sign = Sign()
        newManualKubriko(GeneratedCast(), dialogue).use { game ->
            game.kubriko.get<ViewportManager>().setHeadlessSize(Size(600f, 400f))
            game.actorManager.add(sign)
            game.actorManager.awaitProcessed()
            dialogue.sayAloud(sign, GeneratedLine("Fresh bread, warm bread!"), seconds = 10f)
            game.tick()
            showing { Box(modifier = Modifier.fillMaxSize().background(Color(0xFF204030))) { GeneratedRemarks(dialogue) } }
            val before = onNodeWithText("Fresh bread, warm bread!").getBoundsInRoot()
            saveSnapshot("conversation-remark")
            sign.body.position = SceneOffset(50f.sceneUnit, 0f.sceneUnit)
            game.tick()
            waitForIdle()
            val after = onNodeWithText("Fresh bread, warm bread!").getBoundsInRoot()
            assertEquals(true, after.left > before.left, "From $before to $after.")
        }
    }

    private class Sign : Positionable {
        override val body = BoxBody(initialPosition = SceneOffset.Zero, initialSize = SceneSize(100f.sceneUnit, 100f.sceneUnit))
    }

    @Test
    fun nothingIsShownWhileNothingIsSaid() = showingBox { game, dialogue ->
        dialogue.end()
        game.tick()
        waitForIdle()
        onNodeWithText("The old smith").assertDoesNotExist()
    }
}
