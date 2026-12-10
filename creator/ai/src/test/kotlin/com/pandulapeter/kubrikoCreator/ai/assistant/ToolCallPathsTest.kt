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

import com.agentclientprotocol.model.SessionUpdate
import com.agentclientprotocol.model.ToolCallContent
import com.agentclientprotocol.model.ToolCallId
import com.agentclientprotocol.model.ToolCallLocation
import com.agentclientprotocol.model.ToolKind
import kotlin.test.Test
import kotlin.test.assertEquals

class ToolCallPathsTest {
    private val id = ToolCallId("call-1")
    private val notes = listOf(ToolCallLocation("notes.txt"))

    @Test
    fun aCallThatEditsDeletesOrMovesChangesTheFilesItNames() {
        listOf(ToolKind.EDIT, ToolKind.DELETE, ToolKind.MOVE).forEach { kind ->
            assertEquals(listOf("notes.txt"), SessionUpdate.ToolCallUpdate(id, kind = kind, locations = notes).editedPaths, kind.name)
        }
    }

    @Test
    fun aCallThatReadsOrRunsChangesNoFileItNames() {
        listOf(ToolKind.READ, ToolKind.SEARCH, ToolKind.EXECUTE, null).forEach { kind ->
            val call = SessionUpdate.ToolCallUpdate(id, kind = kind, locations = notes)
            assertEquals(emptyList(), call.editedPaths, kind?.name)
            assertEquals(listOf("notes.txt"), call.paths, kind?.name)
        }
    }

    @Test
    fun aCallShowingADiffChangesItsFileWhateverItsKind() {
        val call = SessionUpdate.ToolCallUpdate(id, kind = ToolKind.OTHER, locations = notes, content = listOf(ToolCallContent.Diff("other.txt", "new", "old")))
        assertEquals(listOf("notes.txt", "other.txt"), call.editedPaths)
    }
}
