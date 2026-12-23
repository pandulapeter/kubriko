/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.ui.actorTypes

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.kubrikoCreator.ui.components.scrollEdgeFades

/**
 * The [EditorNote]s above a list, one under the other, which scroll rather than push the list out of the way.
 */
@Composable
internal fun EditorNotes(modifier: Modifier = Modifier, notes: @Composable () -> Unit) {
    val scroll = rememberScrollState()
    Column(
        modifier = modifier.heightIn(max = 168.dp).scrollEdgeFades(scroll, MaterialTheme.colorScheme.surface, length = 24.dp).verticalScroll(scroll),
    ) {
        notes()
    }
}
