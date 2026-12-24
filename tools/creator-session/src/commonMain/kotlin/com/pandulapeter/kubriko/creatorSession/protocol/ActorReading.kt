/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.creatorSession.protocol

import kotlinx.serialization.Serializable

/**
 * What an Actor of the running game was doing when it was read ([SessionCommand.ReadActors]).
 *
 * @param id Tells the Actor apart from every other one for as long as it is in the game.
 * @param instance Which of the Kubriko instances the game's `CreatorEntryPoint` reports the Actor is in, from 0.
 * @param type The simple name of the Actor's class, or its full name if it has none.
 * @param x Where the Actor is in the Scene, horizontally, or null if it has no position or no finite one.
 * @param y Where the Actor is in the Scene, vertically, or null if it has no position or no finite one.
 * @param state The name of the state the Actor is in, or null if the game tells none.
 * @param rule Where the rule that decided the state is among the rules of the Actor's type, from 0, or null if none did.
 */
@Serializable
data class ActorReading(
    val id: Int,
    val instance: Int,
    val type: String,
    val x: Float? = null,
    val y: Float? = null,
    val state: String? = null,
    val rule: Int? = null,
)
