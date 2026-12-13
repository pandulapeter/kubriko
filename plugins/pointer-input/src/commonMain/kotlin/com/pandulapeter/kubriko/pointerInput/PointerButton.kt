/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.pointerInput

import kotlin.jvm.JvmInline

/**
 * A button of a pointer: one of the mouse's buttons, or the contact of a touch or a stylus, which is always [Primary].
 *
 * Reported by [PointerInputAware.onPointerPressed] and [PointerInputAware.onPointerReleased], and collected into a
 * [PointerButtonSet] for the buttons a pointer holds.
 */
@JvmInline
value class PointerButton internal constructor(internal val index: Int) {

    internal val bit get() = 1 shl index

    override fun toString() = when (this) {
        Primary -> "Primary"
        Secondary -> "Secondary"
        Tertiary -> "Tertiary"
        Back -> "Back"
        Forward -> "Forward"
        else -> "PointerButton($index)"
    }

    companion object {
        /**
         * The main button: usually the left mouse button, and every touch or stylus contact.
         */
        val Primary = PointerButton(0)

        /**
         * The secondary button, usually the right mouse button.
         */
        val Secondary = PointerButton(1)

        /**
         * The tertiary button, usually the middle mouse button or a pressed scroll wheel.
         */
        val Tertiary = PointerButton(2)

        /**
         * The mouse's "back" side button, where it has one.
         */
        val Back = PointerButton(3)

        /**
         * The mouse's "forward" side button, where it has one.
         */
        val Forward = PointerButton(4)

        internal const val COUNT = 5
    }
}
