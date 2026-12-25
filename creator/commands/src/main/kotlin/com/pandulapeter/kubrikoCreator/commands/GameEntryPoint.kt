/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * One of the ways the project starts its game: a project may have several of one kind (a demo beside the full game).
 *
 * @param id How the AI and the project's settings name it.
 * @param kind What kind of place it is played on.
 * @param name What the user calls it in IntelliJ, or null if it has no name of its own there.
 * @param isChosen Whether it is the one of its kind the user plays.
 */
@Serializable
public data class GameEntryPoint(
    @SerialName("id") val id: String,
    @SerialName("kind") val kind: PlayTarget.Kind,
    @SerialName("name") val name: String? = null,
    @SerialName("isChosen") val isChosen: Boolean = false,
)
