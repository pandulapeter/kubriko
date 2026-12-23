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
import com.agentclientprotocol.model.ToolKind

/**
 * Every path [this] call names, as the agent wrote it.
 */
internal val SessionUpdate.ToolCallUpdate.paths: List<String>
    get() = locations.orEmpty().map { it.path } + diffs.map { it.path }

/**
 * The paths of the files [this] call says it changes.
 */
internal val SessionUpdate.ToolCallUpdate.editedPaths: List<String>
    get() = if (kind in editingKinds || diffs.isNotEmpty()) paths else emptyList()

/**
 * Whether [this] call may change the project's files, going by its kind.
 */
internal val SessionUpdate.ToolCallUpdate.mayChangeFiles: Boolean
    get() = kind !in readingKinds

private val SessionUpdate.ToolCallUpdate.diffs get() = content.orEmpty().filterIsInstance<ToolCallContent.Diff>()

private val editingKinds = setOf(ToolKind.EDIT, ToolKind.DELETE, ToolKind.MOVE)
private val readingKinds = setOf(ToolKind.READ, ToolKind.SEARCH, ToolKind.THINK, ToolKind.FETCH, ToolKind.SWITCH_MODE)
