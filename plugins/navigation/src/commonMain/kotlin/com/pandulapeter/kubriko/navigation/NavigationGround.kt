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

import com.pandulapeter.kubriko.types.SceneOffset
import com.pandulapeter.kubriko.types.SceneUnit

/**
 * Tells where nobody can walk for reasons no collision mask shows, such as water or a slope.
 *
 * Asked about single places, mostly once for each until [NavigationManager.invalidateGround] says that it changed, so it has to
 * give the same answer until then. It is called on the thread the game ticks on and shouldn't allocate.
 */
fun interface NavigationGround {

    /**
     * How far [position] is from the nearest place that can't be walked on: zero or less where it can't be itself, and
     * [Float.POSITIVE_INFINITY] where nothing is near.
     *
     * Whoever is wider than that around their center doesn't go there. A game that only knows whether a place can be walked on
     * may answer with zero and infinity, which keeps centers off the blocked places rather than whole bodies, and may miss a
     * blocked place, or a passage, narrower than the one walking. With real distances, a passage just wide enough is found, and since
     * a line is only asked about every half radius, a body reaches over a blocked place by some 3% of its radius at most.
     *
     * @param position The place asked about, in scene units.
     */
    fun roomAt(position: SceneOffset): SceneUnit
}
