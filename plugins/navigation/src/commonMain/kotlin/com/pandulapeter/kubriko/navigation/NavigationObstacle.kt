/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.navigation

import com.pandulapeter.kubriko.collision.Collidable

/**
 * An actor that is in the way of others, by the shape of its collision mask: a [Navigator] finds its way around it.
 *
 * Only standing still puts it in the way. One that starts moving is left out until it has stood still for half a second,
 * since a way around where it was would be out of date on every frame, so what moves into another on its way still has to be
 * stopped by the game, for example with [com.pandulapeter.kubriko.collision.extensions.slidingMovement]. One added to the
 * scene is in the way at once.
 */
interface NavigationObstacle : Collidable {

    /**
     * Whether the actor is in the way now, read on every tick: a door returns false while it is open. True by default.
     */
    val isNavigationObstacle: Boolean get() = true
}
