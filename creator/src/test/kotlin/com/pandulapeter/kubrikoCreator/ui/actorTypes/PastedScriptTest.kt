/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.withKeyDown
import com.pandulapeter.kubrikoCreator.actors.ActorTypeDefinition
import com.pandulapeter.kubrikoCreator.actors.ActorTypeFamily
import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.BlockScope
import com.pandulapeter.kubrikoCreator.actors.CastMemberDefinition
import com.pandulapeter.kubrikoCreator.actors.ConversationBlock
import com.pandulapeter.kubrikoCreator.actors.Conversations
import com.pandulapeter.kubrikoCreator.actors.EventDefinition
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.actors.NoteBlock
import com.pandulapeter.kubrikoCreator.actors.Speaker
import com.pandulapeter.kubrikoCreator.commands.actorTypes.WrittenPage
import com.pandulapeter.kubrikoCreator.testing.saveSnapshot
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.shortcutKey
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * Pastes texts where Blocks are cards, and scripts whose speakers aren't in the cast.
 */
@OptIn(ExperimentalTestApi::class)
class PastedScriptTest {
    private val stop = BlockDefinition.Stop()
    private val ball = ActorTypeDefinition("Ball", events = listOf(EventDefinition(EventType.EVERY_FRAME, blocks = listOf(BlockDefinition.Log("first"), stop))))

    private fun ComposeUiTest.click(text: String) {
        onAllNodesWithText(text).onLast().performClick()
        waitForIdle()
    }

    /**
     * The text is read off the main thread, which no idling waits for.
     */
    private fun ComposeUiTest.awaitText(text: String) = waitUntil(timeoutMillis = 10_000) { onAllNodesWithText(text, substring = true).fetchSemanticsNodes().isNotEmpty() }

    @Test
    fun aTextPastedAmongCardsIsReadAndAddedAfterTheBlockSelected() = uiTest(width = 1400, height = 900) {
        val edited = EditedType(ball)
        edited.clipboard.text = "Greet the player"
        showing { CompositionLocalProvider(LocalPageViewSetting provides PageViewSetting(isPage = false, onChange = {})) { edited.Editor() } }
        onAllNodesWithContentDescription("Drag to move").onFirst().performClick()
        waitForIdle()
        onRoot().performKeyInput { withKeyDown(shortcutKey) { pressKey(Key.V) } }
        waitForIdle()
        awaitText("1 line was read.")
        onNodeWithText("Paste text").assertExists()
        saveSnapshot("pasted-among-cards")
        assertEquals(ball, edited.current)
        click("Add what was read")
        assertEquals(listOf(BlockDefinition.Log("first"), NoteBlock("Greet the player"), stop), edited.current.events.single().blocks)
        assertEquals(1, edited.undoableSteps)
    }

    @Test
    fun whoIsNotInTheCastJoinsItOnlyOnceTheirTypeIsChosen() = uiTest(width = 1000, height = 700) {
        val definition = Conversations.standIn(emptyList())
        val types = listOf(ActorTypeDefinition("Villager"))
        val scope = BlockScope.of(definition, types, family = ActorTypeFamily(types))
        val added = mutableListOf<WrittenPage>()
        showing { PastedPageDialog(PastedPage("Marta: Hello.", place = null), definition, scope, place = null, onAdded = { page -> null.also { added += page } }, onDismiss = {}) }
        awaitText("Marta isn't in the cast")
        awaitText("A new conversation, Conversation")
        saveSnapshot("script-pasted-unknown-speaker")
        click("Add what was read")
        click("Add to the cast as")
        click("Villager")
        awaitText("Marta joins the cast")
        saveSnapshot("script-pasted-new-speaker")
        click("Add what was read")
        assertEquals(listOf(emptyList(), listOf(CastMemberDefinition("Marta", "Villager"))), added.map { it.newCast })
        assertEquals(listOf<BlockDefinition>(NoteBlock("Marta: Hello."), ConversationBlock.Say(Speaker.Member("Marta"), "Hello.")), added.map { it.events.single().blocks.single() })
    }
}
