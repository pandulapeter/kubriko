/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubriko.collision

import com.pandulapeter.kubriko.actor.traits.Positionable
import com.pandulapeter.kubriko.collision.mask.CollisionMask

/**
 * A trait for actors that can collide with other actors.
 *
 * Implementing this interface allows the actor to be processed by the [CollisionManager].
 */
interface Collidable : Positionable {

    /**
     * The shape used for collision detection. It doesn't follow the [body] by itself: an actor that moves has to set the
     * mask's [CollisionMask.position] too, and one that rotates or changes size the mask's rotation or size.
     *
     * It is read on every tick, so it should return a mask that is kept rather than build a new one. It may return another one while the
     * actor is in the scene. Collisions are detected with that one from the next tick of the [CollisionManager] on. If it is replaced during
     * such a tick, by a [CollisionDetector] that was told of a collision, the detectors told after that one may still miss it.
     */
    val collisionMask: CollisionMask
}
