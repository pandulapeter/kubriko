/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.pointerInput.implementation

import androidx.compose.ui.geometry.Offset
import com.pandulapeter.kubriko.pointerInput.PointerButtonSet
import kotlin.concurrent.Volatile

/**
 * A pressed pointer: the [buttons] it holds, and where it is, which every copy made by [withButtons] shares.
 */
internal class PressedPointer private constructor(
    val buttons: PointerButtonSet,
    private val latestPosition: Position,
) {
    constructor(buttons: PointerButtonSet, position: Offset) : this(buttons, Position(position))

    var position
        get() = latestPosition.value
        set(value) {
            latestPosition.value = value
        }

    fun withButtons(buttons: PointerButtonSet) = PressedPointer(buttons, latestPosition)

    private class Position(@Volatile var value: Offset)
}
