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
 * The [PointerButton]s a pointer holds at once. A value class over a bit mask, so creating and passing one never
 * allocates.
 */
@JvmInline
value class PointerButtonSet internal constructor(internal val mask: Int) {

    /**
     * Whether no button is held.
     */
    val isEmpty: Boolean get() = mask == 0

    /**
     * Whether [button] is held.
     */
    operator fun contains(button: PointerButton) = mask and button.bit != 0

    /**
     * Whether [button] is held and no other button is.
     */
    fun isOnly(button: PointerButton) = mask == button.bit

    /**
     * This set with [button] held as well.
     */
    operator fun plus(button: PointerButton) = PointerButtonSet(mask or button.bit)

    /**
     * This set without [button].
     */
    operator fun minus(button: PointerButton) = PointerButtonSet(mask and button.bit.inv())

    internal operator fun plus(other: PointerButtonSet) = PointerButtonSet(mask or other.mask)

    internal operator fun minus(other: PointerButtonSet) = PointerButtonSet(mask and other.mask.inv())

    override fun toString(): String {
        if (isEmpty) return "PointerButtonSet()"
        val names = StringBuilder()
        for (index in 0 until PointerButton.COUNT) {
            val button = PointerButton(index)
            if (button in this) {
                if (names.isNotEmpty()) names.append(", ")
                names.append(button)
            }
        }
        return "PointerButtonSet($names)"
    }

    companion object {
        /**
         * The set with no button held.
         */
        val Empty = PointerButtonSet(0)

        /**
         * The set holding [button] alone.
         */
        fun of(button: PointerButton) = PointerButtonSet(button.bit)
    }
}
