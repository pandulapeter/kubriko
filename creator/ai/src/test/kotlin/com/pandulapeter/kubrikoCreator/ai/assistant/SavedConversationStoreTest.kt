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

import org.junit.Assume.assumeNoException
import org.junit.Assume.assumeTrue
import java.io.File
import java.io.IOException
import java.nio.file.Files
import kotlin.io.path.createTempDirectory
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals

class SavedConversationStoreTest {
    private val directory = createTempDirectory().toFile()
    private val file = File(directory, "conversations.json")
    private val breakout = File("/projects/breakout")
    private val projects = listOf("one", "two", "three").map { File("/projects/$it") }
    private val greeting = listOf(KeptMessage(isFromUser = true, text = "Hello"))

    @AfterTest
    fun tearDown() {
        directory.deleteRecursively()
    }

    private fun saved(id: String, updatedAt: Long, agentId: String = "claude-acp", project: File = breakout) =
        SavedConversation(project.absolutePath, agentId, id, "Title $id", updatedAt)

    @Test
    fun conversationsAreKeptPerProjectAndAgentNewestFirst() {
        val store = SavedConversationStore(file)
        store.save(saved("a", 1))
        store.save(saved("b", 2))
        store.save(saved("c", 3, agentId = "antigravity-acp"))
        store.save(saved("d", 4, project = File("/projects/other")))
        assertEquals(listOf("b", "a"), SavedConversationStore(file).of(breakout, "claude-acp").map { it.id })
        assertEquals(listOf("c"), store.of(breakout, "antigravity-acp").map { it.id })
    }

    @Test
    fun savingAgainReplacesItAndOnlyTheNewestStay() {
        val store = SavedConversationStore(file, conversationsPerProject = 2)
        store.save(saved("a", 1))
        store.save(saved("b", 2))
        store.save(saved("a", 3))
        store.save(saved("c", 4))
        assertEquals(listOf("c", "a"), store.of(breakout, "claude-acp").map { it.id })
    }

    @Test
    fun aSummaryStaysUntilATurnNotesAnother() {
        val store = SavedConversationStore(file)
        store.save(saved("a", 1).copy(summary = "Made the Ball faster."))
        store.save(saved("a", 2, agentId = "antigravity-acp"))
        assertEquals(false, store.of(breakout, "claude-acp").single().isSummaryEarlier)
        store.save(saved("a", 3))
        val kept = store.of(breakout, "claude-acp").single()
        assertEquals("Made the Ball faster.", kept.summary)
        assertEquals(true, kept.isSummaryEarlier)
        assertEquals(null, store.of(breakout, "antigravity-acp").single().summary)
        store.save(saved("a", 4).copy(summary = "Added lives."))
        assertEquals("Added lives.", store.of(breakout, "claude-acp").single().summary)
        assertEquals(false, store.of(breakout, "claude-acp").single().isSummaryEarlier)
    }

    @Test
    fun removingForgetsOnlyThatConversation() {
        val store = SavedConversationStore(file)
        store.save(saved("a", 1))
        store.save(saved("b", 2))
        store.save(saved("a", 3, agentId = "antigravity-acp"))
        store.remove(breakout, "claude-acp", "a")
        assertEquals(listOf("b"), store.of(breakout, "claude-acp").map { it.id })
        assertEquals(listOf("a"), store.of(breakout, "antigravity-acp").map { it.id })
    }

    @Test
    fun anUnreadableFileMeansNone() {
        file.writeText("nope")
        assertEquals(emptyList(), SavedConversationStore(file).of(breakout, "claude-acp"))
    }

    @Test
    fun anUnreadableFileIsntLost() {
        file.writeText("{ not a list")
        val store = SavedConversationStore(file)
        store.save(saved("a", 1))
        assertEquals("{ not a list", File(directory, "conversations.json.bak").readText())
        assertEquals(listOf("a"), store.of(breakout, "claude-acp").map { it.id })
    }

    @Test
    fun conversationsThatCantBeReadForAMomentArentReplaced() {
        SavedConversationStore(file).apply {
            save(saved("a", 1))
            save(saved("b", 2))
        }
        SavedConversationStore(file, readText = lockedOnce()).save(saved("c", 3))
        assertEquals(listOf("b", "a"), SavedConversationStore(file).of(breakout, "claude-acp").map { it.id })
    }

    /**
     * Reads the file, failing the first time as if another program held it for a moment.
     */
    private fun lockedOnce(): (File) -> String {
        var isLocked = true
        return { file -> if (isLocked) throw IOException("Locked.").also { isLocked = false } else file.readText() }
    }

    @Test
    fun everyAgentsConversationsAboutAProjectAreListedTogether() {
        val store = SavedConversationStore(file)
        store.save(saved("a", 1))
        store.save(saved("b", 2, agentId = "antigravity-acp"))
        store.save(saved("c", 3, project = File("/projects/other")))
        assertEquals(listOf("b", "a"), store.of(breakout).map { it.id })
    }

    @Test
    fun theMessagesAreKeptWithTheirConversationAndForgottenWithIt() {
        val texts = ConversationTextStore(File(directory, "conversations"))
        val store = SavedConversationStore(file, conversationsPerProject = 2, texts = texts)
        val hello = listOf(KeptMessage(isFromUser = true, text = "Make the ball faster"), KeptMessage(isFromUser = false, text = "Done."))
        store.save(saved("a", 1), hello)
        store.save(saved("b", 2), hello)
        assertEquals(hello, texts.read("claude-acp", "a"))
        store.save(saved("c", 3), hello)
        assertEquals(emptyList(), texts.read("claude-acp", "a"), "dropped beyond the limit, with its messages")
        store.remove(breakout, "claude-acp", "b")
        assertEquals(emptyList(), texts.read("claude-acp", "b"))
        assertEquals(hello, texts.read("claude-acp", "c"))
        store.save(saved("c", 4))
        assertEquals(hello, texts.read("claude-acp", "c"), "a save without messages keeps the ones kept")
    }

    @Test
    fun aProjectOpenedThroughALinkHasItsConversations() {
        val game = File(directory, "game").apply { mkdirs() }
        val link = File(directory, "link")
        try {
            Files.createSymbolicLink(link.toPath(), game.toPath())
        } catch (exception: IOException) {
            assumeNoException(exception)
        }
        assertIsTheSameProject(game, link)
    }

    @Test
    fun aProjectOpenedThroughAPathWithDotsHasItsConversations() {
        val game = File(directory, "game").apply { mkdirs() }
        assertIsTheSameProject(game, File(directory, "other/../game"))
    }

    @Test
    fun aProjectOpenedWithOtherCapitalLettersHasItsConversations() {
        val game = File(directory, "game").apply { mkdirs() }
        val capitalized = File(directory, "GAME")
        assumeTrue(capitalized.exists())
        assertIsTheSameProject(game, capitalized)
    }

    /**
     * Checks that what is saved under either path of one project is listed, searched, and removed through the other.
     */
    private fun assertIsTheSameProject(one: File, other: File) {
        val store = SavedConversationStore(file, texts = ConversationTextStore(File(directory, "conversations")))
        val ball = listOf(KeptMessage(isFromUser = true, text = "Make the ball faster"))
        store.save(saved("a", 1, project = one), ball)
        store.save(saved("b", 2, project = other), ball)
        listOf(one, other).forEach { project ->
            assertEquals(listOf("b", "a"), store.of(project, "claude-acp").map { it.id })
            assertEquals(listOf("b", "a"), store.search(project, "ball", "claude-acp", limit = 10).map { it.conversation.id })
        }
        store.remove(other, "claude-acp", "a")
        assertEquals(listOf("b"), store.of(one).map { it.id })
    }

    @Test
    fun theLeastRecentlyUsedProjectsAreForgottenWithTheirTexts() {
        val texts = ConversationTextStore(File(directory, "conversations"))
        val store = SavedConversationStore(file, texts = texts, projectsKept = { 2 })
        val (one, two, three) = projects
        store.save(saved("one-old", 1, project = one), greeting)
        store.save(saved("two-old", 2, project = two), greeting)
        store.save(saved("two", 3, project = two, agentId = "codex-acp"), greeting)
        store.save(saved("one", 4, project = one), greeting)
        store.save(saved("three", 5, project = three), greeting)
        assertEquals(listOf("one", "one-old"), store.of(one).map { it.id }, "used after two, so its old conversation stays too")
        assertEquals(emptyList(), store.of(two))
        assertEquals(listOf("three"), store.of(three).map { it.id })
        assertEquals(emptyList(), texts.read("claude-acp", "two-old"))
        assertEquals(emptyList(), texts.read("codex-acp", "two"))
        assertEquals(greeting, texts.read("claude-acp", "one-old"))
        assertEquals(3, File(directory, "conversations").listFiles()?.size)
    }

    @Test
    fun aProjectWhoseFolderIsGoneKeepsItsConversations() {
        val game = File(directory, "game").apply { mkdirs() }
        val store = SavedConversationStore(file)
        store.save(saved("a", 1, project = game))
        game.deleteRecursively()
        store.save(saved("b", 2))
        assertEquals(listOf("a"), SavedConversationStore(file).of(game).map { it.id })
    }

    @Test
    fun loweringTheLimitForgetsAtTheNextSave() {
        val texts = ConversationTextStore(File(directory, "conversations"))
        var limit = 3
        val store = SavedConversationStore(file, texts = texts, projectsKept = { limit })
        projects.forEachIndexed { index, project -> store.save(saved(project.name, index.toLong(), project = project), greeting) }
        limit = 2
        assertEquals(listOf("one", "two", "three"), projects.flatMap { store.of(it) }.map { it.id })
        assertEquals(greeting, texts.read("claude-acp", "one"))
        store.save(saved("three", 3, project = projects[2]), greeting)
        assertEquals(listOf("two", "three"), projects.flatMap { store.of(it) }.map { it.id })
        assertEquals(emptyList(), texts.read("claude-acp", "one"))
    }

    @Test
    fun aLimitBelowOneStillKeepsTheProjectSaved() {
        listOf(0, -1, Int.MIN_VALUE).forEach { limit ->
            val store = SavedConversationStore(file, projectsKept = { limit })
            store.save(saved("a", 2, project = projects[0]))
            store.save(saved("b", 1, project = projects[1]))
            assertEquals(listOf("b"), projects.flatMap { store.of(it) }.map { it.id }, "the one saved, though the other's time is later")
        }
    }

    @Test
    fun theProjectsConversationsAreSearchedWhicheverAgentHoldsThem() {
        val store = SavedConversationStore(file, texts = ConversationTextStore(File(directory, "conversations")))
        store.save(saved("a", 1), listOf(KeptMessage(isFromUser = true, text = "Make the ball faster")))
        store.save(saved("b", 2, agentId = "antigravity-acp"), listOf(KeptMessage(isFromUser = false, text = "The ball is faster now.")))
        store.save(saved("c", 3, project = File("/projects/other")), listOf(KeptMessage(isFromUser = true, text = "ball")))
        assertEquals(listOf("b" to true, "a" to false), store.search(breakout, "ball", "claude-acp", limit = 10).map { it.conversation.id to it.isHeldByAnotherAgent })
        assertEquals(emptyList(), SavedConversationStore(file).search(breakout, "ball", "claude-acp", limit = 10), "nothing kept, nothing found")
    }
}
