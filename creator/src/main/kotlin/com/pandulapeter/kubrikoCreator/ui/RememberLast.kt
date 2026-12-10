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
import androidx.compose.runtime.remember
import androidx.compose.ui.node.Ref

/**
 * [value] while there is one and the last there was after, which is what something still shows while it fades out.
 */
@Composable
internal fun <T : Any> rememberLast(value: T?): T? {
    val last = remember { Ref<T>() }
    if (value != null) last.value = value
    return last.value
}
