/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.code

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.pandulapeter.kubrikoCreator.ui.CommittingOpenEdit
import com.pandulapeter.kubrikoCreator.ui.screenplay.PageUnsavedDialog
import com.pandulapeter.kubrikoCreator.workspace.OpenEdit

/**
 * Saves what is typed into the file called [name] before it is left or the game is built, and asks what becomes of it when that
 * can't be done.
 *
 * @param savesWhenGone Whether what is typed is saved as well once this leaves the composition.
 */
@Composable
internal fun CodeLeaving(state: CodeEditorState, name: String, savesWhenGone: Boolean = true) {
    var pendingLeave by remember(state) { mutableStateOf<(() -> Unit)?>(null) }
    val edit: OpenEdit = remember(state) {
        object : OpenEdit {
            override val asksBeforeLeaving get() = state.asksBeforeLeaving

            override fun commit() = state.save()

            override fun saveForBuild(proceed: () -> Unit) = state.save { proceed() }

            override fun leave(proceed: () -> Unit) = state.save { isSaved -> if (isSaved) proceed() else pendingLeave = proceed }
        }
    }
    CommittingOpenEdit(edit, commitsWhenGone = savesWhenGone)
    pendingLeave?.let { proceed ->
        fun retry(isSaved: Boolean) = if (isSaved) proceed() else pendingLeave = proceed
        if (state.theirs != null || state.isUneditable) {
            CodeUnsavedDialog(
                name = name,
                onKeepMine = {
                    pendingLeave = null
                    state.keepMine(::retry)
                }.takeIf { state.theirs != null },
                onDiscard = {
                    pendingLeave = null
                    if (state.theirs != null) state.loadTheirs() else state.discard()
                    proceed()
                },
                onDismiss = { pendingLeave = null },
            )
        } else {
            PageUnsavedDialog(
                name = name,
                isGone = state.isGone,
                onSave = {
                    pendingLeave = null
                    if (state.isGone) state.putBack(::retry) else edit.leave(proceed)
                },
                onDiscard = {
                    pendingLeave = null
                    state.discard()
                    proceed()
                },
                onDismiss = { pendingLeave = null },
            )
        }
    }
}
