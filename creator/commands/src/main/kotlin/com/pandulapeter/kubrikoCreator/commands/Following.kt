/*
 * This file is part of Kubriko.
 * Copyright (c) Pandula Péter 2025-2026.
 * https://github.com/pandulapeter/kubriko
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.kubrikoCreator.commands

/**
 * How what names a renamed or moved thing follows it: [back] to its old name once the change is undone, and [again] to its
 * new one once it is redone. Each works out what to change from the project as it is, in which the thing is called what it
 * leads to.
 */
internal class Following(
    val back: suspend CommandContext.() -> FollowedPlaces,
    val again: suspend CommandContext.() -> FollowedPlaces,
) {
    /**
     * How what names the thing follows it once this change is itself undone.
     */
    val reversed: Following get() = Following(back = again, again = back)
}

/**
 * How what names the thing called [oldName] that a change calls [newName] follows it either way, by [places], which finds
 * what naming its first argument has to name its second one, what the thing is called.
 */
internal fun following(oldName: String, newName: String, places: suspend CommandContext.(from: String, to: String) -> FollowedPlaces): Following =
    Following(back = { places(newName, oldName) }, again = { places(oldName, newName) })
