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

import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.project.ProjectProblem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File

/**
 * Whether the project's folder is gone (deleted, or moved elsewhere while open), as the watcher last found it. Until it
 * is back every change is refused and nothing is regenerated, since every write would only build a project of its own at
 * the old path.
 *
 * @param onBack Called when the folder comes back, to write what is waiting at once rather than after a retry's delay.
 */
internal class ProjectFolderPresence(
    private val rootDirectory: File,
    private val onBack: () -> Unit,
) {
    private val _isGone = MutableStateFlow(false)
    val isGone: StateFlow<Boolean> = _isGone.asStateFlow()

    fun onRootPresence(isPresent: Boolean) {
        if (_isGone.value != isPresent) return
        _isGone.value = !isPresent
        if (isPresent) onBack()
    }

    /**
     * Why no change may be made while the folder is gone, or null while it is there.
     */
    fun rejection(): Rejection? = if (_isGone.value) Rejection(ProjectProblem.FOLDER_GONE, rootDirectory.path) else null
}
