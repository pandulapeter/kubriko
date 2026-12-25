/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors

import com.pandulapeter.kubrikoCreator.schema.Description
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Which of the user's own Blocks ([com.pandulapeter.kubrikoCreator.myBlocks.MyBlocksLibrary]) a project custom Block is a copy of.
 */
@Serializable
@Description("Which of My Blocks a customBlock is a copy of.")
public data class MyBlockOrigin(
    @Description("What it is called there.")
    @SerialName("name") val name: String,
    @Description("The version it was copied as.")
    @SerialName("version") val version: String,
)
