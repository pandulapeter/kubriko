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

/**
 * What came of undoing a turn ([AssistantTurns.undo]).
 *
 * @param leftFileCount How many of the files it changed were left as they are, not counting the generated code.
 * @param isRestUndoable Whether undoing the turn again may put some of those back: the ones changed since the turn, unlike
 *   those someone else changed during it.
 * @param isWaitingForWrites Whether nothing was put back, since a change made since can't be written yet.
 */
public data class UndoneTurn(
    val leftFileCount: Int,
    val isRestUndoable: Boolean,
    val isWaitingForWrites: Boolean = false,
)
