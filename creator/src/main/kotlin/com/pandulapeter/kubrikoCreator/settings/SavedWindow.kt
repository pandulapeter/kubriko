/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.settings

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Where the window was, in dp: its place and size while it floats, also when it [isMaximized], so that making it smaller
 * again brings them back.
 */
@Serializable
internal data class SavedWindow(
    @SerialName("x") val x: Int,
    @SerialName("y") val y: Int,
    @SerialName("width") val width: Int,
    @SerialName("height") val height: Int,
    @SerialName("isMaximized") val isMaximized: Boolean,
)
