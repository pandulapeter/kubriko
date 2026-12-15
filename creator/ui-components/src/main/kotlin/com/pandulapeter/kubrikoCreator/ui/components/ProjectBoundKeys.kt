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
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.onPreviewKeyEvent

/**
 * Takes the undo and redo keys pressed in a field whose every edit already is a change of the project, before the field
 * undoes its own text, and returns whether it took one; null, as it is unless an editor says otherwise, where fields hold
 * text that isn't the project's yet, and in every dialog, which must not undo what is behind it.
 *
 * The fields that read it are those reporting every edit ([BufferedTextField], [NumberField], and [ColorField]), never a
 * search field or a name that is committed later.
 */
public val LocalProjectBoundKeys: ProvidableCompositionLocal<((KeyEvent) -> Boolean)?> = compositionLocalOf { null }

/**
 * Hands the keys pressed in this field to [LocalProjectBoundKeys] first, forgetting the [sentValues] once one is taken:
 * the value it brings back may equal one sent before, and is no late echo of it. While the field [holdsDraft], text it
 * couldn't report (no number, or one it doesn't take), the keys are the field's own, since no step of the project's would
 * take that text back.
 */
@Composable
internal fun Modifier.projectBoundKeys(sentValues: SentValues<*>, holdsDraft: Boolean): Modifier {
    val onKey = LocalProjectBoundKeys.current ?: return this
    return onPreviewKeyEvent { event -> (!holdsDraft && onKey(event)).also { isTaken -> if (isTaken) sentValues.clear() } }
}
