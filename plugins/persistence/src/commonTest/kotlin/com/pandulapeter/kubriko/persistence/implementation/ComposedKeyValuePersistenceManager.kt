/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.persistence.implementation

import androidx.compose.runtime.AbstractApplier
import androidx.compose.runtime.Composition
import androidx.compose.runtime.Recomposer
import kotlinx.coroutines.Dispatchers

/** The platform's own storage of [fileName], through a manager made anew, as after a restart of the game. */
internal fun composedKeyValuePersistenceManager(fileName: String): KeyValuePersistenceManager {
    var manager: KeyValuePersistenceManager? = null
    val composition = Composition(NodelessApplier(), Recomposer(Dispatchers.Default))
    composition.setContent { manager = createKeyValuePersistenceManager(fileName) }
    composition.dispose()
    return checkNotNull(manager)
}

private class NodelessApplier : AbstractApplier<Unit>(Unit) {
    override fun insertBottomUp(index: Int, instance: Unit) = Unit

    override fun insertTopDown(index: Int, instance: Unit) = Unit

    override fun move(from: Int, to: Int, count: Int) = Unit

    override fun remove(index: Int, count: Int) = Unit

    override fun onClear() = Unit
}
