/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ai.assistant

import com.agentclientprotocol.model.ContentBlock
import com.pandulapeter.kubrikoCreator.actors.DefinitionPaths
import com.pandulapeter.kubrikoCreator.actors.EventType
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import kotlin.test.Test
import kotlin.test.assertContains
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class AttentionChipTest {
    private val problem = ConsoleEntry.Problem("Unresolved reference: speed", "Ball.kt:12")

    @Test
    fun theOpenSceneComesBeforeTheSelectedTypeWhichItHides() {
        assertEquals(listOf<AttentionChip>(AttentionChip.Scene("level-1")), AttentionChip.of("level-1", "Ball", false, null))
        assertEquals(listOf<AttentionChip>(AttentionChip.BlockType("Score", true)), AttentionChip.of(null, "Score", true, null))
        assertEquals(emptyList(), AttentionChip.of(null, null, false, null))
    }

    @Test
    fun theLatestProblemIsOfferedAsText() {
        assertEquals(listOf<AttentionChip>(AttentionChip.Problem(problem.message, problem.location)), AttentionChip.of(null, null, false, problem))
        assertEquals(listOf<AttentionChip>(AttentionChip.Problem("The game stopped", null)), AttentionChip.of(null, null, false, ConsoleEntry.SessionFailure("The game stopped")))
    }

    @Test
    fun aChosenProblemReplacesTheLatestOneAndIsSentEvenWhenThatWasTurnedOff() {
        val chosen = ConsoleEntry.Problem("Type mismatch", "Paddle.kt:3")
        assertEquals(
            listOf<AttentionChip>(AttentionChip.Problem("Type mismatch", "Paddle.kt:3", isChosen = true)),
            AttentionChip.of(null, null, false, latestProblem = problem, chosenProblem = chosen),
        )
        val latest = AttentionChip.of(null, null, false, latestProblem = problem).single()
        assertTrue(AttentionChip.of(null, null, false, latestProblem = problem, chosenProblem = problem).single().isSentWith(setOf(latest.key)))
    }

    @Test
    fun chipsAreLinksNamingTheFilesToReadAndAProblemIsText() {
        val scene = AttentionChip.Scene("levels/1-1").toContent() as ContentBlock.ResourceLink
        assertEquals("kubriko-creator://scenes/levels/1-1", scene.uri)
        val type = AttentionChip.BlockType("Ball", isManager = false).toContent() as ContentBlock.ResourceLink
        assertEquals("Actor type Ball", type.name)
        assertContains(type.description.orEmpty(), "Ball.json")
        assertEquals("A problem in the console: Ball.kt:12: Unresolved reference: speed", (AttentionChip.Problem(problem.message, problem.location).toContent() as ContentBlock.Text).text)
    }

    @Test
    fun theGameScreenIsOfferedOnlyWhenItCanBeSentAndIsCapturedWhenSent() = kotlinx.coroutines.test.runTest {
        assertEquals(listOf<AttentionChip>(AttentionChip.GameScreen), AttentionChip.of(null, null, false, null, canSendGameScreen = true))
        val png = byteArrayOf(1, 2, 3)
        val sent = AttentionChip.contentOf(listOf(AttentionChip.Scene("main"), AttentionChip.GameScreen)) { png.takeIf { _ -> it == AttentionChip.GameScreen } }
        assertEquals(3, sent.size)
        val image = sent.last() as ContentBlock.Image
        assertEquals("image/png", image.mimeType)
        assertEquals(java.util.Base64.getEncoder().encodeToString(png), image.data)
        assertEquals(1, AttentionChip.contentOf(listOf(AttentionChip.Scene("main"), AttentionChip.GameScreen)) { null }.size)
    }

    @Test
    fun theScenesPictureIsOfferedWithTheOpenSceneAndSentOnlyOnceTurnedOn() = kotlinx.coroutines.test.runTest {
        assertEquals(
            listOf(AttentionChip.Scene("main"), AttentionChip.SceneScreen("main")),
            AttentionChip.of("main", null, false, null, canSendSceneScreen = true),
        )
        assertEquals(listOf<AttentionChip>(AttentionChip.Scene("main")), AttentionChip.of("main", null, false, null))
        assertEquals(emptyList(), AttentionChip.of(null, "Ball", false, null, canSendSceneScreen = true).filterIsInstance<AttentionChip.Screenshot>())
        val picture = AttentionChip.SceneScreen("main")
        assertFalse(picture.isSentWith(emptySet()))
        assertTrue(picture.isSentWith(setOf(picture.key)))
        assertFalse(AttentionChip.SceneScreen("other").isSentWith(setOf(picture.key)))
        assertTrue(AttentionChip.GameScreen.isSentWith(emptySet()))
        assertFalse(AttentionChip.GameScreen.isSentWith(setOf(AttentionChip.GameScreen.key)))
        val png = byteArrayOf(4, 5)
        val sent = AttentionChip.contentOf(listOf(picture)) { png.takeIf { _ -> it == picture } }
        assertEquals("A picture of the open Scene as the Scene editor shows it follows.", (sent.first() as ContentBlock.Text).text)
        assertEquals(java.util.Base64.getEncoder().encodeToString(png), (sent.last() as ContentBlock.Image).data)
    }

    @Test
    fun theEventShownIsOfferedWithItsTypeAsALinkByItsIndex() {
        val event = AttentionChip.Event("Score", isManager = false, index = 2, type = EventType.KEY_PRESSED)
        assertEquals(
            listOf(AttentionChip.BlockType("Score", false), event),
            AttentionChip.of(null, "Score", false, null, shownEvent = event),
        )
        assertEquals(listOf<AttentionChip>(AttentionChip.BlockType("Ball", false)), AttentionChip.of(null, "Ball", false, null, shownEvent = event))
        assertEquals(listOf<AttentionChip>(AttentionChip.Scene("main")), AttentionChip.of("main", "Score", false, null, shownEvent = event))
        val link = event.toContent() as ContentBlock.ResourceLink
        assertEquals("Event 2 (keyPressed) of Actor type Score", link.name)
        assertEquals("kubriko-creator://types/Score/events/2", link.uri)
        assertContains(link.description.orEmpty(), "Score.json")
    }

    @Test
    fun theSharedCustomBlocksAreNamedAsWhatTheyAreAndWhereTheyAre() {
        val type = AttentionChip.BlockType("project", isManager = false).toContent() as ContentBlock.ResourceLink
        assertEquals("The shared custom Blocks", type.name)
        assertContains(type.description.orEmpty(), DefinitionPaths.PROJECT_BLOCKS_DIRECTORY)
        val event = AttentionChip.Event("project", isManager = false, index = 0, type = EventType.CUSTOM_BLOCK).toContent() as ContentBlock.ResourceLink
        assertTrue(event.name.endsWith("of the shared custom Blocks"), event.name)
        val conversations = AttentionChip.BlockType("conversations", isManager = true).toContent() as ContentBlock.ResourceLink
        assertEquals("The conversations", conversations.name)
        assertContains(conversations.description.orEmpty(), ".kubriko/conversations")
    }
}
