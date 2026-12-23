/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.actors.store

/**
 * What is known of some of the definition files. [current] always tells of the files the definitions in memory came from:
 * what was read after them ([onRead]) takes its place only once memory took it too ([onTaken]), so a read that is dropped
 * changes nothing.
 */
internal class KnownState<T : Any> {

    /**
     * Null until the first read is taken.
     */
    var current: T? = null
    private var read: T? = null

    fun onRead(state: T) {
        read = state
    }

    fun onTaken() {
        read?.let { current = it }
        read = null
    }
}
