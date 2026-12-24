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
 * What is still to be made at this place, in words: it does nothing in the game, and the health checks count it as unfinished
 * until the Blocks doing what it says take its place.
 */
@Serializable
@SerialName("note")
@Description("Does nothing in the game: says in words what is still to be made at this place, and becomes a comment in the generated code. The health checks list it as unfinished, so put the Blocks that do what it says in its place.")
public data class NoteBlock(
    @Description("What is still to be made, as in \"Greet the player by name\".")
    @SerialName("text") val text: String = "",
) : BlockDefinition
