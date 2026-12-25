/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.sceneRuntime.played

import java.util.concurrent.ConcurrentHashMap
import java.util.prefs.AbstractPreferences

internal class InMemoryPreferences(parent: InMemoryPreferences?, name: String) : AbstractPreferences(parent, name) {
    private val values = HashMap<String, String>()

    /**
     * The keys written since this was last cleared. Kubriko's storage writes every value back once it was read.
     */
    val writtenKeys: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private val children = HashMap<String, InMemoryPreferences>()

    override fun putSpi(key: String, value: String) {
        values[key] = value
        writtenKeys += key
    }

    override fun getSpi(key: String): String? = values[key]

    override fun removeSpi(key: String) {
        values.remove(key)
    }

    override fun removeNodeSpi() = Unit

    override fun keysSpi(): Array<String> = values.keys.toTypedArray()

    override fun childrenNamesSpi(): Array<String> = children.keys.toTypedArray()

    override fun childSpi(name: String): AbstractPreferences = children.getOrPut(name) { InMemoryPreferences(this, name) }

    override fun syncSpi() = Unit

    override fun flushSpi() = Unit
}
