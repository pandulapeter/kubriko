/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.sprites

import com.pandulapeter.kubrikoCreator.commands.CommandExecutor
import com.pandulapeter.kubrikoCreator.commands.Invocation
import com.pandulapeter.kubrikoCreator.commands.Rejection
import com.pandulapeter.kubrikoCreator.workspace.SelectionController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Applies [invocation], which makes the sprite at [path], and opens it at once unless it is rejected, [state] knowing that
 * its file is still to come until a scan found it or making it failed.
 *
 * @return Why it was rejected, or null if it is being made.
 */
internal fun CommandExecutor.makeSprite(invocation: Invocation<*>, path: String, selection: SelectionController?, state: SpriteEditorState, scope: CoroutineScope): Rejection? {
    state.onSpriteAwaited(path)
    val rejection = dispatchIfValidWatching(
        invocation = invocation,
        onSuccess = {
            scope.launch {
                try {
                    context.rescanFiles()
                } finally {
                    state.onSpriteSettled(path)
                }
            }
        },
        onFailure = { state.onSpriteSettled(path) },
    )
    if (rejection == null) selection?.openSprite(path) else state.onSpriteSettled(path)
    return rejection
}
