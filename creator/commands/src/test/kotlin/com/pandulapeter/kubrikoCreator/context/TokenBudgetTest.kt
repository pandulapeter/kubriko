/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.context

import com.pandulapeter.kubrikoCreator.commands.CommandContext
import com.pandulapeter.kubrikoCreator.commands.CommandRegistry
import com.pandulapeter.kubrikoCreator.commands.commandContext
import com.pandulapeter.kubrikoCreator.foundation.EditorMutation
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertTrue

class TokenBudgetTest {

    @Test
    fun theToolListStaysUnderItsBudget() {
        assertUnder(TOOL_LIST_BUDGET - PLANNED_TOOLS.values.sum(), "The tool list", CommandRegistry.editor.tools.joinToString("") { it.name + it.description + it.inputSchema })
    }

    @Test
    fun theToolsLoadedFromTheStartStayUnderTheirBudget() {
        val alwaysLoaded = CommandRegistry.editor.tools.filter { it.isAlwaysLoaded }
        assertUnder(ALWAYS_LOADED_BUDGET, "The tools loaded from the start", alwaysLoaded.joinToString("") { it.name + it.description + it.inputSchema })
    }

    @Test
    fun theDigestOfBreakoutStaysUnderItsBudget() = runTest {
        assertUnder(DIGEST_BUDGET, "The digest", DigestText.of(breakout().projectDigest()))
    }

    @Test
    fun thePageIndexStaysUnderItsBudgetHoweverManyPagesThereAre() {
        listOf(5, 30, 1_000).forEach { count ->
            val pages = (1..count).associate { "part-${it % 7}/page-$it" to "# Page $it\n\n" + "What this part of the game does, for the player. ".repeat(4) }
            assertUnder(PAGE_INDEX_BUDGET, "The index of $count pages", checkNotNull(PageIndexText.of(pages)))
        }
    }

    @OptIn(EditorMutation::class)
    private fun TestScope.breakout(): CommandContext {
        val context = commandContext(*BreakoutFixture.types.toTypedArray())
        context.scenes.write("level-1", BreakoutFixture.level)
        context.scenes.write("game-over", emptyList())
        context.scenes.descriptions.set("level-1", "the first level")
        return context
    }

    private fun assertUnder(budget: Int, what: String, text: String) {
        val tokens = tokensOf(text)
        assertTrue(tokens <= budget, "$what grew to about $tokens tokens, over its budget of $budget.")
    }

    /**
     * About how many tokens [text] costs: Claude's tokenizer averages close to four characters a token on English and JSON.
     */
    private fun tokensOf(text: String) = text.length / CHARACTERS_PER_TOKEN

    /**
     * Each budget sits a little above what it costs now, so that it can't creep up unnoticed: raise one only for a
     * reason, and lower it after a change that makes it cheaper.
     */
    private companion object {
        const val CHARACTERS_PER_TOKEN = 4

        /**
         * Agents work on the project's files, so a tool is only for what those can't do.
         */
        const val TOOL_LIST_BUDGET = 5_130

        /**
         * What the tools still planned (`plan/`) may take of it. One that lands leaves this list, and one that needs more than
         * its share is planned again first.
         */
        val PLANNED_TOOLS = mapOf(
            "running a rehearsal and reading its results" to 350,
            "the debugger's game tools" to 500,
            "playing from an entry point" to 100,
        )
        const val ALWAYS_LOADED_BUDGET = 1_250
        const val DIGEST_BUDGET = 300

        /**
         * A conversation starts with it, so a screenplay too large for it lists its folders instead ([PageIndexText]).
         */
        const val PAGE_INDEX_BUDGET = 1_030
    }
}
