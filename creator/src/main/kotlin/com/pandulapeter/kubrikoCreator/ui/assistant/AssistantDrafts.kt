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
import com.pandulapeter.kubrikoCreator.ai.assistant.AssistantChat
import java.util.WeakHashMap

/**
 * What the user is writing to the assistant, a text per conversation, which the workspace keeps, since the AI panel
 * leaves the composition whenever it closes. A conversation that is gone takes its text with it.
 */
internal class AssistantDrafts {
    private val drafts = WeakHashMap<AssistantChat, TextFieldState>()

    /**
     * The composer's text in [chat], empty until something is typed there.
     */
    fun of(chat: AssistantChat): TextFieldState = drafts.getOrPut(chat) { TextFieldState() }
}
