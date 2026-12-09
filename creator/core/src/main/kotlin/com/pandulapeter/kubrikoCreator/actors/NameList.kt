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

/**
 * [names] in their order, telling whether it holds a name without going through them, since what judges and generates
 * Blocks asks that of every name a Block takes.
 */
internal class NameList(private val names: List<String>) :
    AbstractList<String>(),
    RandomAccess {
    private val set = names.toHashSet()

    override val size: Int get() = names.size

    override fun get(index: Int): String = names[index]

    override fun contains(element: String): Boolean = element in set

    override fun containsAll(elements: Collection<String>): Boolean = set.containsAll(elements)
}
