/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.benchmark

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performTextInput
import com.pandulapeter.kubrikoCreator.code.CodeLanguage
import com.pandulapeter.kubrikoCreator.testing.showing
import com.pandulapeter.kubrikoCreator.testing.uiTest
import com.pandulapeter.kubrikoCreator.ui.code.CodeEditor
import com.pandulapeter.kubrikoCreator.ui.code.CodeEditorState
import org.junit.Assume.assumeTrue
import kotlin.test.Test

/**
 * Times a character typed in the middle of Kotlin files of growing size, until it is laid out and drawn. Only runs with
 * `KUBRIKO_CREATOR_BENCHMARK=true`, and prints its numbers.
 */
@OptIn(ExperimentalTestApi::class)
class CodeEditorBenchmarkTest {

    @Test
    fun typingInFilesOfGrowingSize() {
        assumeTrue(System.getenv("KUBRIKO_CREATOR_BENCHMARK") == "true")
        listOf(100, 500, 1_000, 2_000, 5_000).forEach(::timeTyping)
    }

    private fun timeTyping(lineCount: Int) = uiTest {
        val text = List(lineCount) { index -> LINES[index % LINES.size] }.joinToString("\n")
        val state = CodeEditorState(text) { _, _, onResult -> onResult(true) }
        val start = System.nanoTime()
        showing {
            CodeEditor(
                modifier = Modifier.fillMaxSize(),
                state = state,
                language = CodeLanguage.KOTLIN,
                name = "Code",
                focusRequester = remember { FocusRequester() },
            )
        }
        waitForIdle()
        val opening = System.nanoTime() - start
        state.goTo(line = lineCount / 2)
        waitForIdle()
        val field = onNodeWithContentDescription("Code")
        repeat(WARMING_CHARACTERS) { field.performTextInput("w") }
        waitForIdle()
        val typingStart = System.nanoTime()
        repeat(TIMED_CHARACTERS) {
            field.performTextInput("t")
            waitForIdle()
        }
        println("BENCHMARK A file of %5d lines (%7d characters): opened in %8.1f ms, a character typed in %8.1f ms".format(lineCount, text.length, opening / 1e6, (System.nanoTime() - typingStart) / 1e6 / TIMED_CHARACTERS))
    }

    private companion object {
        const val WARMING_CHARACTERS = 10
        const val TIMED_CHARACTERS = 20
        val LINES = listOf(
            "    private fun jump(height: Float = 1.5f) { // Up, and down again.",
            "        val steps = maxOf(0, (height * 10).toInt())",
            "        if (steps > 3 && isOnGround) {",
            "            velocity = SceneOffset(velocity.x, (-steps).sceneUnit)",
            "            println(\"Jumping \${steps} steps\")",
            "        }",
            "    }",
            "",
        )
    }
}
