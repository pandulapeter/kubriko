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

import kotlinx.coroutines.flow.MutableStateFlow

/**
 * Publishes [actors] unless they are the very ones published before. A `StateFlow` ignores a list that is merely equal,
 * but an actor that overrides `equals` may have been replaced by another instance, which everyone has to follow from now
 * on: going through [empty] first is what makes the flow take the list, at the price of being empty for a moment.
 */
internal fun <L : List<*>> MutableStateFlow<L>.publishActors(actors: L, empty: L) {
    if (value == actors) {
        if (value.contentEquals(actors)) return
        value = empty
    }
    value = actors
}
