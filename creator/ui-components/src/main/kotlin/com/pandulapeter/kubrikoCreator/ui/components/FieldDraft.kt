/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import com.pandulapeter.kubrikoCreator.foundation.FieldEdits

/**
 * The text of a field whose edits change a value of the model, which may follow later or refuse them. What is typed stays, with
 * the focus or without it, until it is known what came of it; then the field shows the value there is. A value changed elsewhere
 * shows at once while nothing is waited for.
 */
@Stable
public class FieldDraft<T : Any> internal constructor(text: String) {

    /**
     * What the field shows.
     */
    public var text: String by mutableStateOf(text)
        internal set
    internal var isFocused by mutableStateOf(false)
    internal val sentValues = SentValues<T>()
    internal val edits = FieldEdits()

    /**
     * Whether another value than the last one typed came from the model while an edit was waited for.
     */
    internal var isOtherShownLater = false

    /**
     * Shows [newText], and has [report] ask for [value], what it means, unless it means nothing, which is null.
     */
    public fun change(newText: String, value: T?, report: (T) -> Unit) {
        text = newText
        if (value == null) return
        sentValues.add(value)
        edits.asking { report(value) }
    }
}

/**
 * Remembers the [FieldDraft] of a field for [value], or for none (null).
 *
 * @param format The text of a value.
 * @param shows Whether a text already stands for a value, however it is written.
 */
@Composable
public fun <T : Any> rememberFieldDraft(value: T?, format: (T?) -> String, shows: (text: String, value: T?) -> Boolean): FieldDraft<T> {
    val draft = remember { FieldDraft<T>(format(value)) }
    val showValue by rememberUpdatedState { if (!shows(draft.text, value)) draft.text = format(value) }
    LaunchedEffect(value) {
        val isEcho = value != null && draft.sentValues.isEcho(value)
        draft.isOtherShownLater = draft.edits.isWaiting && !isEcho
        if (!draft.edits.isWaiting && (!isEcho || !draft.isFocused)) showValue()
    }
    LaunchedEffect(draft.isFocused) {
        if (!draft.isFocused && !draft.edits.isWaiting) {
            draft.sentValues.clear()
            showValue()
        }
    }
    LaunchedEffect(draft) {
        draft.edits.collectOutcomes { isLastRefused ->
            awaitNewValue()
            if (isLastRefused || !draft.isFocused || draft.isOtherShownLater) showValue()
            if (isLastRefused || !draft.isFocused) draft.sentValues.clear()
            draft.isOtherShownLater = false
        }
    }
    return draft
}

/**
 * What the field of [draft] needs to know of the focus and the keys. While it [holdsDraft], text it couldn't report, the keys are
 * the field's own ([projectBoundKeys]).
 */
@Composable
public fun Modifier.draftField(draft: FieldDraft<*>, holdsDraft: Boolean): Modifier =
    followingFocus(draft).projectBoundKeys(draft.sentValues, holdsDraft)

/**
 * Tells [draft] whether its field has the focus, for a field whose undo keys aren't the project's.
 */
public fun Modifier.followingFocus(draft: FieldDraft<*>): Modifier = onFocusChanged { draft.isFocused = it.isFocused }
