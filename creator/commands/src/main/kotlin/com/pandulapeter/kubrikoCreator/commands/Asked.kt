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

import com.pandulapeter.kubrikoCreator.actors.BlockTypeDefinition

/**
 * What a change the user asks for in a type's editor was asked for in, since a change ahead of it may move or change what it is
 * about before its turn comes: it is made to the same Event, Block, or text then, wherever that is
 * ([WriteCommand.followed]), and refused once it is gone.
 *
 * @param shown The type as it was shown, which the indexes in the change's input are of.
 * @param field What tells the field it was typed into apart from the others, or null if it was chosen.
 * @param onMade Told when the change is made.
 * @param onRefused Told when the change isn't made after all, for the place that asked to say so.
 */
public data class Asked(
    val shown: BlockTypeDefinition,
    val field: Any? = null,
    val onMade: () -> Unit = {},
    val onRefused: (AskedAndRefused) -> Unit = {},
)

/**
 * Why a change that was [Asked] for wasn't made.
 *
 * @param commandName The change, as its command is called.
 * @param changedBy The newest change an AI client, an undo, or a redo made to the type while this one waited, if there was one.
 */
public data class AskedAndRefused(
    val commandName: String,
    val rejection: Rejection,
    val changedBy: ChangeRecord?,
)
