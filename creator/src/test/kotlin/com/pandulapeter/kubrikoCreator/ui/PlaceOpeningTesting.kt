/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui

import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition
import com.pandulapeter.kubrikoCreator.project.CreatorProject
import com.pandulapeter.kubrikoCreator.testing.FakeBlockTypeRepository
import com.pandulapeter.kubrikoCreator.testing.testDirectory
import com.pandulapeter.kubrikoCreator.workspace.SelectionController
import com.pandulapeter.kubrikoCreator.workspace.workspaceController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel

/**
 * Runs [block] with what the center of a real workspace of [types] shows, for a [PlaceOpening] that goes somewhere.
 */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.withSelection(types: List<BlockTypeDefinition>, block: (SelectionController) -> Unit) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    val controller = workspaceController(
        project = CreatorProject(rootDirectory = testDirectory(), name = "game"),
        parentScope = scope,
        ioDispatcher = Dispatchers.IO,
        scanResources = { _, _ -> emptyMap() },
        blockTypeRepository = FakeBlockTypeRepository(types),
        openGitRepository = { null },
    )
    try {
        waitUntil(timeoutMillis = 5_000) { types.all { controller.selection.hasType(it.name) } }
        block(controller.selection)
    } finally {
        controller.close()
        scope.cancel()
    }
}
