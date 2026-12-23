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

import androidx.compose.runtime.Composable
import com.pandulapeter.kubrikoCreator.ai.assistant.AssistantPanelModel
import com.pandulapeter.kubrikoCreator.ui.components.LocalSystemOpening

/**
 * Opens the agents' log in the system's app for it, or null where agents keep none.
 */
@Composable
internal fun AssistantPanelModel.agentLogOpening(): (() -> Unit)? {
    val systemOpening = LocalSystemOpening.current
    return errorLogFile?.let { file -> { systemOpening.openFile(file) } }
}
