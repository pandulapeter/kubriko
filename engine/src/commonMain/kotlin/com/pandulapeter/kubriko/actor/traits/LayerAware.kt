/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.actor.traits

import com.pandulapeter.kubriko.actor.Actor

/**
 * Should be implemented by [Actor]s that belong to a specific rendering layer.
 */
interface LayerAware : Actor {

    /**
     * The index of the layer this actor belongs to.
     * Layers are drawn in increasing order of their index, so a larger one is on top. Null is a layer of its own, drawn
     * behind all the others, which modifiers of a single layer (such as a shader with a [layerIndex]) can't be applied to.
     */
    val layerIndex: Int? get() = 0
}
