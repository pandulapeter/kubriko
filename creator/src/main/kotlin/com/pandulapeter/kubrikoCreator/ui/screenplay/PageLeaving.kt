/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.screenplay

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.pandulapeter.kubrikoCreator.ui.CommittingOpenEdit
import com.pandulapeter.kubrikoCreator.workspace.OpenEdit

/**
 * Saves what is typed into the page [name] before it is left, and asks what becomes of it when that can't be done: the page
 * is left only once it is saved, put back ([onPutBack]) when its file [isGone], or given up.
 */
@Composable
internal fun PageLeaving(state: PageEditorState, name: String, isGone: Boolean, onPutBack: PageSaving) {
    var pendingLeave by remember(state) { mutableStateOf<(() -> Unit)?>(null) }
    val edit: OpenEdit = remember(state) {
        object : OpenEdit {
            override val asksBeforeLeaving get() = state.asksBeforeLeaving

            override fun commit() = state.finish()

            override fun leave(proceed: () -> Unit) = state.leave(onSaved = proceed, onNotSaved = { pendingLeave = proceed })
        }
    }
    CommittingOpenEdit(edit)
    pendingLeave?.let { proceed ->
        PageUnsavedDialog(
            name = name,
            isGone = isGone,
            onSave = {
                pendingLeave = null
                if (isGone) state.putBack(onPutBack, onDone = proceed) else edit.leave(proceed)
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

/**
 * Creates the page again as it was typed, through [onPutBack], calling [onDone] once it is there.
 */
internal fun PageEditorState.putBack(onPutBack: PageSaving, onDone: () -> Unit = {}) {
    finish()
    val page = text
    onPutBack(page) { isSaved ->
        if (isSaved) {
            countAsSaved(page)
            onDone()
        }
    }
}
