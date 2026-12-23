/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands.actorTypes

import com.pandulapeter.kubrikoCreator.actors.BlockDefinition
import com.pandulapeter.kubrikoCreator.actors.NumberRole
import com.pandulapeter.kubrikoCreator.actors.NumberValue
import com.pandulapeter.kubrikoCreator.actors.isFinite
import com.pandulapeter.kubrikoCreator.actors.numberUses
import com.pandulapeter.kubrikoCreator.commands.CommandProblem
import com.pandulapeter.kubrikoCreator.commands.Rejection

/**
 * Why a number [block] takes isn't one its field does ([NumberRole]), if any isn't.
 */
internal fun validateNumbers(block: BlockDefinition): Rejection? = block.numberUses.let { uses ->
    Rejection(CommandProblem.NUMBER_INVALID).takeIf { uses.any { !it.value.isFinite } }
        ?: uses.firstOrNull { !it.isAccepted }?.let { Rejection(problemOf(it.role)) }
        ?: Rejection(CommandProblem.NUMBER_EDGE_ACROSS).takeIf { uses.any { it.readsEdgeAcross } }
        ?: Rejection(CommandProblem.NUMBER_EDGE_NOT_TAKEN).takeIf { uses.any { it.readsEdgeNotTaken } }
}

private fun problemOf(role: NumberRole) = when (role) {
    NumberRole.OPACITY -> CommandProblem.OPACITY_OUT_OF_RANGE
    NumberRole.SIZE -> CommandProblem.SIZE_NEGATIVE
    NumberRole.SCALE -> CommandProblem.SCALE_NEGATIVE
    NumberRole.VOLUME -> CommandProblem.VOLUME_OUT_OF_RANGE
    NumberRole.ZOOM -> CommandProblem.ZOOM_OUT_OF_RANGE
    NumberRole.SHAKE -> CommandProblem.SHAKE_NEGATIVE
    NumberRole.X, NumberRole.Y, NumberRole.VALUE, NumberRole.MEASURE, NumberRole.DIRECTION, NumberRole.ANGLE, NumberRole.SPEED, NumberRole.PACE,
    NumberRole.DISTANCE, NumberRole.TIME, NumberRole.COUNT, NumberRole.CHANCE, NumberRole.CHANGE,
    -> CommandProblem.NUMBER_INVALID
}

/**
 * Whether [this] is drawn anew each time it is read, as a list's item at a random position is too.
 */
internal val NumberValue.isRandom: Boolean get() = this is NumberValue.Random || (this is NumberValue.Item && position.isRandom)
