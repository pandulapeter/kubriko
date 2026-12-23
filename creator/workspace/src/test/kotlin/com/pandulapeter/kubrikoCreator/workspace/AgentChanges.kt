/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

import java.io.File

/**
 * Has a turn of the assistant write [text] into [file] of the open project.
 */
internal suspend fun WorkspaceController.agentWrites(file: File, text: String) {
    val revision = commands.changeLog.revision
    commands.turns.begin("conversation", revision)
    file.apply { parentFile.mkdirs() }.writeText(text)
    commands.turns.end("conversation", revision)
}
