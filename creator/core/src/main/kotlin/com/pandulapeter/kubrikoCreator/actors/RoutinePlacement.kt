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
 * Whether a kind of Block works in routines ([EventType.isRoutine]), elsewhere, or both. A custom Block is either: it takes
 * time once it holds a Block that does, so whether one works in it is up to its scope ([waitProblem]).
 */
public enum class RoutinePlacement {
    ANYWHERE,

    /** A Block that takes time ([TimeBlock]), which only a routine can wait for. */
    ONLY_IN_ROUTINES,

    /** Run the parent's Event, since a child's routine replaces its parent's as a whole. */
    OUTSIDE_ROUTINES,
    ;

    /**
     * Whether a Block placed so works in an Event of [eventType].
     */
    public fun allows(eventType: EventType): Boolean = when (this) {
        ANYWHERE -> true
        ONLY_IN_ROUTINES -> eventType.isRoutine || eventType.isCustomBlock
        OUTSIDE_ROUTINES -> !eventType.isRoutine
    }
}
