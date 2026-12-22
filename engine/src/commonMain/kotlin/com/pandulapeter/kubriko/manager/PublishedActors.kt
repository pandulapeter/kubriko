/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.manager

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toPersistentList
import kotlin.concurrent.Volatile

/**
 * A list the batch processor derives from the scene and the tick thread reads. Not a `StateFlow`, which would ignore a list
 * that equals the one before although an actor in it was replaced by an equal one.
 */
internal class PublishedActors<T> {
    @Volatile
    var value: PersistentList<T> = persistentListOf()
        private set

    /** Keeps the published instance while [actors] are the very ones it holds. */
    fun publish(actors: List<T>) {
        if (!value.contentEquals(actors)) value = actors.toPersistentList()
    }

    fun append(actors: List<T>) {
        if (actors.isNotEmpty()) value = value.addingAll(actors)
    }
}
