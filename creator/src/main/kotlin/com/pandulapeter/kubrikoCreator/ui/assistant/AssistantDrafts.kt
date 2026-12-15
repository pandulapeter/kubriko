/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.assistant

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.pandulapeter.kubrikoCreator.ai.assistant.AssistantChat
import com.pandulapeter.kubrikoCreator.console.ConsoleEntry
import java.util.WeakHashMap

/**
 * What the user is writing to the assistant, a text per conversation, which the workspace keeps, since the AI panel
 * leaves the composition whenever it closes. A conversation that is gone takes its text with it.
 */
internal class AssistantDrafts {
    private val drafts = WeakHashMap<AssistantChat, TextFieldState>()
    private var textOfNextConversation = ""

    /**
     * The problem the user asks the assistant about, which goes with the next message sent, in place of the latest one.
     */
    var chosenProblem: ConsoleEntry.Failing? by mutableStateOf(null)
        private set

    /**
     * The composer's text in [chat], empty until something is typed there.
     */
    fun of(chat: AssistantChat): TextFieldState = drafts.getOrPut(chat) { TextFieldState(textOfNextConversation).also { textOfNextConversation = "" } }

    /**
     * Sends [problem] with the next message, and writes [request] into the composer of [chat], unless the user is writing
     * something there already; without a conversation yet, into the next one's.
     */
    fun askAbout(problem: ConsoleEntry.Failing, request: String, chat: AssistantChat?) {
        chosenProblem = problem
        if (chat == null) {
            textOfNextConversation = request
        } else {
            of(chat).let { if (it.text.isBlank()) it.setTextAndPlaceCursorAtEnd(request) }
        }
    }

    /**
     * Forgets the [chosenProblem], once it was sent or the console no longer shows it.
     */
    fun forgetProblem() {
        chosenProblem = null
    }
}
