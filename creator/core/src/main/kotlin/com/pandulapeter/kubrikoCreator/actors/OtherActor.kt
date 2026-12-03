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
 * The other Actor some Blocks reach as `other`: the one a collision Event's Actor hit, the sender of a custom Event, or the
 * one a With Actors section runs for.
 *
 * @param actorType The Actor type it is of (or of one inheriting from it), or null when it may be any Actor.
 */
public data class OtherActor(
    val actorType: String? = null,
) {
    public companion object {
        /**
         * What Kotlin calls it.
         */
        public const val NAME: String = "other"
    }
}
