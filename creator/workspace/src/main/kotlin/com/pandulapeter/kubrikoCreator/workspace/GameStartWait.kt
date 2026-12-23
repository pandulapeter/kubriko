/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

/**
 * Why the user's game waits to start, though they asked for it, and what it waits for.
 *
 * @param isUncompared Whether it can't be told if the game's code changed, rather than that it did.
 * @param isAssistantAtWork Whether the assistant works, so that more may change any moment.
 * @param startsOnceAssistantIsDone Whether the user chose to have it start by itself then
 *   ([WorkspacePlaying.playOnceAssistantIsDone]).
 */
public data class GameStartWait(
    val isUncompared: Boolean = false,
    val isAssistantAtWork: Boolean = false,
    val startsOnceAssistantIsDone: Boolean = false,
)
