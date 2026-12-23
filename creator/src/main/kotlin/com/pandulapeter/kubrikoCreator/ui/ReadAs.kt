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

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString

/**
 * Has a screen reader say [words] for this part of a row, along with the row's own texts. A content description would be
 * said instead of them, since Compose for Desktop names a row by its descriptions alone when there are any.
 */
internal fun Modifier.readAs(words: String): Modifier = semantics { text = AnnotatedString(words) }
