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

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.compositionLocalOf
import com.pandulapeter.kubrikoCreator.workspace.OpenEdit
import com.pandulapeter.kubrikoCreator.workspace.OpenEdits

/**
 * What the user is changing in the workspace that isn't applied yet, or null outside one.
 */
internal val LocalOpenEdits = compositionLocalOf<OpenEdits?> { null }

/**
 * Commits [edit] before something else is shown or the project closes, and as this leaves the screen some other way, which
 * is too late once the project is closing.
 */
@Composable
internal fun CommittingOpenEdit(edit: OpenEdit, commitsWhenGone: Boolean = true) {
    val openEdits = LocalOpenEdits.current
    DisposableEffect(openEdits, edit) {
        val registration = openEdits?.register(edit)
        onDispose {
            registration?.close()
            if (commitsWhenGone) edit.commit()
        }
    }
}
