/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.workspace

/**
 * Something the user is changing that isn't applied as it is typed or moved but a moment later, such as the page typed into,
 * a name before it is done, or the Actors a held arrow key moves. Registered in [OpenEdits] while it is on the screen.
 */
public fun interface OpenEdit {
    /**
     * Applies what waits, if anything does, so that it counts among the changes a closing project still makes.
     */
    public fun commit()

    /**
     * Whether leaving would ask the user first, since what was changed can't be applied.
     */
    public val asksBeforeLeaving: Boolean get() = false

    /**
     * Applies what waits, then runs [proceed]: at once, or as soon as it is known to be applied, or the user gave it up.
     */
    public fun leave(proceed: () -> Unit) {
        commit()
        proceed()
    }

    /**
     * Applies what a build is to compile, then runs [proceed] whether or not that worked, asking nothing. An edit that
     * only counts once the user is done with it leaves it waiting.
     */
    public fun saveForBuild(proceed: () -> Unit): Unit = proceed()
}
