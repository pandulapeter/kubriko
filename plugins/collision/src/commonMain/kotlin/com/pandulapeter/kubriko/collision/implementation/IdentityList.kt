/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.collision.implementation

import kotlinx.collections.immutable.ImmutableList

/**
 * The same list as [elements] to everyone but another [IdentityList], which it only equals if it holds the very same instances.
 *
 * A `StateFlow` ignores a value that equals the one before, but an actor that overrides `equals` may have been replaced by an equal one,
 * which everyone has to follow from now on.
 */
internal class IdentityList<E>(private val elements: ImmutableList<E>) : ImmutableList<E> by elements {

    override fun equals(other: Any?) = if (other is IdentityList<*>) hasSameInstancesAs(other) else elements == other

    override fun hashCode() = elements.hashCode()

    override fun toString() = elements.toString()

    private fun hasSameInstancesAs(other: IdentityList<*>): Boolean {
        if (size != other.size) return false
        for (index in indices) {
            if (this[index] !== other[index]) return false
        }
        return true
    }
}
