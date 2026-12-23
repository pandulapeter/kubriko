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

import androidx.compose.runtime.Immutable

/**
 * Something a [CenterNotice] offers to do about what it says, one of which may be the button that stands out.
 */
@Immutable
internal class NoticeAction(
    val label: String,
    val isPrimary: Boolean = false,
    val isEnabled: Boolean = true,
    val onClick: () -> Unit,
)
